# ASSIGNMENT 1 
# Health Check Service – PostgreSQL + Java +Spring Boot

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

- `docker compose ps`            # check container status
- `docker compose logs -f db`   # view database logs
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

-------------------------------------------------------------------------------------
# ASSIGNMENT 2
## RESTful API - User and Product Management
## Prerequisites

- Follow the same environment setup and configuration as stated in Assignment 1 above
- Ensure PostgreSQL is running via Docker Compose
- Configure the same environment variables in your IDE

# API Endpoints

## User Management

1. Create User

- ```POST /v1/user```
- Content-Type: application/json
- No Authorization required
- Response: 201 Created with user details in JSON format
```json 
{
"email": "user@example.com",
"password": "securePassword123",
"first_name": "John",
"last_name": "Doe"
} 
```
2. Get User Information

- ```GET /v1/user/{userId}```
- Authorization: Basic [base64(email:password)]
- Response: 200 OK with user details in JSON format

3. Update User Information

- ```PUT /v1/user/self```
- Authorization: Basic [base64(email:password)]
- Content-Type: application/json
- Response: 204 No Content
```json
{
"first_name": "UpdatedFirstName",
"last_name": "UpdatedLastName",
"password": "newPassword123"
}
```
## Product Management

1. Create Product

```POST /v1/product```
- Authorization: Basic [base64(email:password)]
- Content-Type: application/json
- Response: 201 Created with product details in JSON format
```json
{
"name": "Product Name",
"description": "Product Description",
"sku": "PROD-12345",
"manufacturer": "Manufacturer Name",
"quantity": 10
}
```

2. Get Product

```GET /v1/product/{productId}```
- No Authorization required
- Response: 200 OK with product details in JSON format

3. Update Product (PUT)

```PUT /v1/product/{productId}```
- Authorization: Basic [base64(email:password)]
- Content-Type: application/json
- All fields must be provided
- Response: 204 No Content

```json
{
"name": "Updated Product Name",
"description": "Updated Description",
"sku": "PROD-12345-UPDATED",
"manufacturer": "Updated Manufacturer",
"quantity": 15
}
```

4. Update Product (PATCH)

```PATCH /v1/product/{productId}```
- Authorization: Basic [base64(email:password)]
- Content-Type: application/json
- Can update one or more fields
- Response: 204 No Content
```json
{
"quantity": 20
}
```

5. Delete Product

```DELETE /v1/product/{productId}```
- Authorization: Basic [base64(email:password)]
- Response: 204 No Content

## Deployment to Digital Ocean
- Follow the steps below to deploy the application to Digital Ocean:
- Log in to DigitalOcean → Click "Create" → "Droplets"
- Choose Image: Ubuntu 24.04 LTS
- Choose Size: Basic plan (2GB RAM recommended)
- Choose Region: Select closest to you (eg - New York)
- Authentication:
  - Select "SSH keys"
  - Add your existing SSH key (~/.ssh/id_rsa_digitalocean.pub)
- Click "Create Droplet"
  - Note the IP address (e.g., 68.183.151.93)

- Upload Project Files to Droplet
  - Use SCP upload project files to the droplet:
  - Make sure you have .env file, webapp.zip, and setup.sh script ready.
  - Run the following commands from your local machine terminal:
  ```sh
  scp -i ~/.ssh/id_rsa_digitalocean .env root@YOUR_DROPLET_IP:/tmp/
  scp -i ~/.ssh/id_rsa_digitalocean webapp.zip root@YOUR_DROPLET_IP:/tmp/
  scp -i ~/.ssh/id_rsa_digitalocean webapp/scripts/setup.sh root@YOUR_DROPLET_IP:/tmp/
  ```
- Connect to Droplet via SSH
- ```sh
  ssh -i ~/.ssh/id_rsa_digitalocean root@YOUR_DROPLET_IP
  ```
- Verify files are uploaded:
- ```sh
  ls -lh /tmp/webapp.zip /tmp/.env /tmp/setup.sh
  ```
- If needed, make setup.sh executable:
- ```sh
  chmod +x /tmp/setup.sh
  ```
- Run Setup Script
- ```sh
  bash /tmp/setup.sh /tmp/webapp.zip /tmp/.env
  ``` 
- Check User(webappuser) is running the application and not root:
- ```sh
  ps aux | grep java
  # or check with maven command
  ps aux | grep "mvn spring-boot:run" | grep -v grep | awk '{print $1}'
  ```
  
- Useful commands for server
```bash
  # connect to server
    ssh -i ~/.ssh/csye6225-aws ubuntu@$PUBLIC_IP
  # check service status
    sudo systemctl status webapp.service
  # check live logs
    sudo tail -f /opt/csye6225/logs/application.log -> to check live logs
```
  
Thank you for reviewing the README file! If you have any questions or need further assistance, feel free to ask.
  


