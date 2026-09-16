# App de Entrenamiento

Proyecto Spring Boot + Java + SQLite + Thymeleaf.

## Requisitos

- Java 17
- Internet la primera vez que Maven Wrapper necesite descargar Maven

## Arranque

```bash
./mvnw spring-boot:run
```

Después abre `http://localhost:8080`.

## Usuarios iniciales

- Entrenador: `entrenador@local` / `entrenador123`
- Jugador: `jugador@local` / `jugador123`

## Tests

```bash
./mvnw test
```

Los tests usan `entrenamiento-test.db` mediante `src/test/resources/application.properties` y no modifican la base de datos real `entrenamiento.db`.

## Base de datos

La aplicación usa `entrenamiento.db` en la raíz del proyecto.


## Corrección de asociaciones
Al iniciar, la aplicación elimina automáticamente asociaciones antiguas de ejercicios que ya no existen.
