
# ASSIGNMENT 1 
# Health Check Service – PostgreSQL + Spring Boot

## Prerequisites To Run the Application:
## 1. Configure Docker Environment

- Create a file named .env in the same directory as docker-compose.yml and set:
- DB_NAME=
- DB_USER=
- DB_PASSWORD=
- DB_PORT=

- Docker Compose automatically reads this file when you start the container.

## 2. Start PostgreSQL with Docker

- From the project root run In terminal run this cmd to start PostgreSQL in a Docker container:
```sh
     docker compose up -d
```

## Useful commands:

- ```docker compose ps```            # check container status
- ```docker compose logs -f db```   # view database logs
- `docker compose stop`          # stop container (keep data)
- `docker compose down`        # stop & remove container (keep data)
- `docker compose down -v`       # stop & remove container and delete data volume (fresh DB)


## 3. Configure IntelliJ Environment Variables
- In IntelliJ:
- Run → Edit Configurations → Environment variables, add:
- DB_HOST=HOST;DB_NAME=NAME;DB_USER=USER;DB_PASSWORD=PASSWORD;DB_PORT=PORT

## 4. Run the Spring Boot Application

## 5. Test the /healthz Endpoint
- From Postman -
- Use this request URL - http://localhost:8080/healthz
- Method - GET
- No Body
- Send the request and check the response.

## To test error scenarios:
- Database Down – expect HTTP 503 Service Unavailable:
- stop the Docker container: by running
- ```docker compose down``` or ```docker compose stop```
- again hit the endpoint: ```curl -i http://localhost:8080/healthz``` and expect 503 Service Unavailable
- start docker again using ```docker compose up -d``` and hit endpoint and expect 200 OK again


## Old container conflict:
```docker stop pg14``` && ```docker rm pg14```
```docker compose up -d```

