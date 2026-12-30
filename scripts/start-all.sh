#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
P1=""; P2="instance2"
if [ "$1" = "h2" ]; then P1="h2"; P2="h2,instance2"; fi
mkdir -p logs
(cd eureka-server && mvn spring-boot:run -Dspring-boot.run.profiles=peer1 > ../logs/eureka1.log 2>&1 &)
(cd eureka-server && mvn spring-boot:run -Dspring-boot.run.profiles=peer2 > ../logs/eureka2.log 2>&1 &)
sleep 30
(cd vehicle-rental-service && mvn spring-boot:run -Dspring-boot.run.profiles="$P1" > ../logs/ms-8082.log 2>&1 &)
sleep 18
(cd vehicle-rental-service && mvn spring-boot:run -Dspring-boot.run.profiles="$P2" > ../logs/ms-8083.log 2>&1 &)
echo "Eureka : http://localhost:8761 et http://localhost:8762"
echo "Frontend : http://localhost:8082 et http://localhost:8083"
