"""
ORCHESTRATOR-SERVICE (Python / FastAPI) — microservice « commun » de la plateforme Tabaani.
 - s'enregistre dans Eureka (py_eureka_client) sous le nom ORCHESTRATOR-SERVICE
 - orchestre des appels vers VEHICLE-RENTAL-SERVICE et PAYMENT-SERVICE (résolus via Eureka, sans adresse en dur)
 - expose un équivalent minimal de Spring Boot Actuator : /actuator/health, /actuator/info, /actuator/metrics
"""
import json
import os
import platform
try:
    import resource  # module Unix uniquement
except ImportError:  # Windows
    resource = None
import socket
import time
from contextlib import asynccontextmanager

import jwt
import py_eureka_client.eureka_client as eureka_client
from fastapi import Depends, FastAPI, Header, HTTPException

APP_NAME = "ORCHESTRATOR-SERVICE"
PORT = int(os.getenv("PORT", "8086"))
EUREKA_URL = os.getenv("EUREKA_URL", "http://localhost:8761/eureka/,http://localhost:8762/eureka/")
HOST = os.getenv("HOSTNAME_OVERRIDE", socket.gethostname())

ISSUER = os.getenv("KEYCLOAK_ISSUER_URI", "http://localhost:8099/realms/tabaani")
JWKS = jwt.PyJWKClient(os.getenv("KEYCLOAK_JWK_SET_URI", f"{ISSUER}/protocol/openid-connect/certs"), timeout=5)
AUDIENCE = "vehicle-rental-service"


def require_token(authorization: str | None = Header(default=None)) -> str:
    """Valide le jeton Keycloak (signature, expiration, émetteur, audience)."""
    scheme, _, token = (authorization or "").partition(" ")
    if scheme != "Bearer" or not token:
        raise HTTPException(401, "Unauthorized")
    try:
        key = JWKS.get_signing_key_from_jwt(token).key
        jwt.decode(token, key, algorithms=["RS256"], issuer=ISSUER, audience=AUDIENCE,
                   options={"require": ["exp", "sub"]})
    except jwt.PyJWTError as e:
        raise HTTPException(401, "Unauthorized") from e
    return authorization


state = {"started_at": time.time(), "eureka_registered": False, "calls": 0, "errors": 0}


@asynccontextmanager
async def lifespan(_app: FastAPI):
    try:
        await eureka_client.init_async(
            eureka_server=EUREKA_URL,
            app_name=APP_NAME,
            instance_id=f"{APP_NAME}:{PORT}",
            instance_host=HOST,
            instance_port=PORT,
            health_check_url=f"http://{HOST}:{PORT}/actuator/health",
            status_page_url=f"http://{HOST}:{PORT}/actuator/info",
        )
        state["eureka_registered"] = True
    except Exception as e:  # Eureka absent : le service démarre quand même
        print(f"[{APP_NAME}] Eureka registration failed: {e}")
    yield
    try:
        await eureka_client.stop_async()
    except Exception:
        pass


app = FastAPI(title="Orchestrator Service", version="1.0.0",
              description="Microservice commun (Python) - agrège Location + Paiement", lifespan=lifespan)


async def call(app_name: str, path: str, token: str | None = None):
    """Appel REST vers un autre MS, adresse résolue par Eureka. Retourne (json | None, code HTTP)."""
    headers = {"Authorization": token} if token else None
    state["calls"] += 1
    try:
        body = await eureka_client.do_service_async(app_name, path, return_type="string", headers=headers)
        return json.loads(body), 200
    except Exception as e:
        code = getattr(e, "code", None) or getattr(e, "status", None)
        state["errors"] += 1
        if code is None:
            raise HTTPException(503, f"{app_name} is unavailable") from e
        return None, int(code)


@app.get("/api/orchestrateur/reservations/{reservation_id}/resume", tags=["Orchestration"],
         summary="Vue unifiée d'une réservation : état (Location) + caution (Paiement)")
async def resume(reservation_id: int, authorization: str = Depends(require_token)):
    reservation, code = await call("VEHICLE-RENTAL-SERVICE", f"/api/locations/{reservation_id}", authorization)
    if code == 404:
        raise HTTPException(404, f"Reservation {reservation_id} not found")
    if reservation is None:
        raise HTTPException(502, f"VEHICLE-RENTAL-SERVICE answered {code}")
    payment, _ = await call("PAYMENT-SERVICE", f"/api/paiements/reservation/{reservation_id}", authorization)
    return {"reservation": reservation, "caution": payment,
            "etat_global": ("CONFIRMEE_CAUTION_PAYEE" if payment and payment.get("status") == "SUCCEEDED"
                            else "EN_ATTENTE_OU_REFUSEE")}


@app.get("/api/orchestrateur/vehicules/{vehicle_id}/fiche", tags=["Orchestration"],
         summary="Véhicule + ses périodes de disponibilité (Location)")
async def fiche(vehicle_id: int, authorization: str = Depends(require_token)):
    vehicle, code = await call("VEHICLE-RENTAL-SERVICE", f"/api/vehicules/{vehicle_id}", authorization)
    if vehicle is None:
        raise HTTPException(code, f"VEHICLE-RENTAL-SERVICE answered {code}")
    periods, code = await call("VEHICLE-RENTAL-SERVICE", f"/api/vehicules/{vehicle_id}/disponibilites", authorization)
    return {"vehicule": vehicle, "disponibilites": periods}


# ----------------------------------------------------------- équivalents d'Actuator
@app.get("/actuator/health", tags=["Actuator"])
async def health():
    return {"status": "UP", "components": {"eureka": {"status": "UP" if state["eureka_registered"] else "DOWN"}}}


@app.get("/actuator/info", tags=["Actuator"])
async def info():
    return {"app": {"name": "Orchestrator Service", "description": "Microservice commun (Python) - Tabaani", "version": "1.0.0"},
            "python": platform.python_version()}


@app.get("/actuator/metrics", tags=["Actuator"])
async def metrics():
    return {"names": ["process.uptime", "process.memory.maxrss.kb", "orchestrator.calls", "orchestrator.errors"],
            "values": {"process.uptime": round(time.time() - state["started_at"]),
                       "process.memory.maxrss.kb": (resource.getrusage(resource.RUSAGE_SELF).ru_maxrss if resource else 0),
                       "orchestrator.calls": state["calls"], "orchestrator.errors": state["errors"]}}