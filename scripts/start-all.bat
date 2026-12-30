@echo off
setlocal
REM Lance les deux Eureka et les deux instances du microservice.
REM Par defaut : MySQL XAMPP sur 127.0.0.1:3306, base vehicle_rental_db.
REM Usage : scripts\start-all.bat       (MySQL/XAMPP)
REM         scripts\start-all.bat h2    (base H2 de test, sans MySQL)
set P1=
set P2=instance2
if /I "%1"=="h2" (set P1=h2& set P2=h2,instance2)
cd /d %~dp0..
start "eureka-peer1" cmd /k "cd eureka-server && mvn spring-boot:run -Dspring-boot.run.profiles=peer1"
start "eureka-peer2" cmd /k "cd eureka-server && mvn spring-boot:run -Dspring-boot.run.profiles=peer2"
echo Attente du demarrage des serveurs Eureka...
timeout /t 30 /nobreak >nul
start "vehicle-8082" cmd /k "cd vehicle-rental-service && mvn spring-boot:run -Dspring-boot.run.profiles=%P1%"
timeout /t 18 /nobreak >nul
start "vehicle-8083" cmd /k "cd vehicle-rental-service && mvn spring-boot:run -Dspring-boot.run.profiles=%P2%"
echo.
echo Eureka : http://localhost:8761 et http://localhost:8762
echo Frontend : http://localhost:8082 et http://localhost:8083
echo Actuator : http://localhost:8082/actuator/health
endlocal
