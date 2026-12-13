FROM eclipse-temurin:21-jre-jammy
ARG JAR_FILE=target/eventoitch-0.0.1-SNAPSHOT.jar
COPY ${JAR_FILE} app_eventoitch.jar
# Hora de México: "hoy", la agenda y la ventana de asistencia dependen de la zona horaria
ENV TZ=America/Mexico_City
EXPOSE 9091
ENTRYPOINT ["java", "-jar", "app_eventoitch.jar"]
