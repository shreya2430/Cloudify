# Cloud-Native Web Application

A production-grade RESTful API built with Spring Boot, featuring user authentication, product management, and cloud-native architecture deployed on AWS.

## Architecture Overview

This application is part of a comprehensive cloud infrastructure project featuring:
- RESTful API with Spring Boot and PostgreSQL
- AWS S3 integration for image storage
- SNS event publishing for email verification
- CloudWatch monitoring and logging
- Health check endpoints for load balancer integration
- 90%+ test coverage following TDD practices

**Related Repositories:**
- [Infrastructure (Terraform)](https://github.com/shreya2430/infra-core) - AWS infrastructure automation
- [Serverless](https://github.com/shreya2430/lambda-email-verification) - Email verification system

## Features

### User Management
- **User Registration** - Create new user accounts with secure password hashing (Bcrypt)
- **User Authentication** - HTTP Basic Authentication for secure API access
- **Profile Management** - Update user information with proper authorization
- **Email Verification** - Automated email verification workflow via SNS

### Product Management
- **CRUD Operations** - Complete product lifecycle management
- **Image Upload** - Store product images securely in AWS S3
- **Inventory Tracking** - Real-time quantity management
- **Owner Authorization** - Only product owners can modify their products

### Health Monitoring
- **Health Check Endpoint** - `/healthz` for load balancer integration
- **Database Connectivity** - Validates PostgreSQL connection
- **CloudWatch Integration** - Custom metrics and application logs

## Tech Stack

- **Backend:** Spring Boot 3.x, Java 17
- **Database:** PostgreSQL 14
- **Security:** Spring Security, Bcrypt password hashing
- **Cloud Services:** AWS S3, AWS SNS, AWS CloudWatch
- **Testing:** JUnit 5, Mockito, Spring Boot Test
- **Build Tool:** Maven
- **Containerization:** Docker, Docker Compose

## Prerequisites

- Java 17 or higher
- Maven 3.8+
- Docker & Docker Compose
- PostgreSQL 14 (via Docker)
- AWS Account (for S3 and SNS integration)

## Local Development Setup

### 1. Configure Environment Variables

Create a `.env` file in the project root:
```env
DB_NAME=your_database_name
DB_USER=your_database_user
DB_PASSWORD=your_secure_password
DB_PORT=5432
DB_HOST=localhost

AWS_REGION=us-east-1
AWS_S3_BUCKET_NAME=your-s3-bucket-name
AWS_SNS_TOPIC_ARN=your-sns-topic-arn
```

### 2. Start PostgreSQL with Docker
```bash
# Start PostgreSQL container
docker compose up -d

# Verify container is running
docker compose ps

# View database logs
docker compose logs -f db
```

### 3. Configure IDE (IntelliJ IDEA)

**Run → Edit Configurations → Environment Variables:**
```
DB_HOST=localhost
DB_NAME=your_database_name
DB_USER=your_database_user
DB_PASSWORD=your_secure_password
DB_PORT=5432
AWS_REGION=us-east-1
AWS_S3_BUCKET_NAME=your-s3-bucket-name
AWS_SNS_TOPIC_ARN=your-sns-topic-arn
```

### 4. Build and Run
```bash
# Build the project
mvn clean install

# Run the application
mvn spring-boot:run

# Or run with tests
mvn clean test spring-boot:run
```

The application will start on `http://localhost:8080`

## API Endpoints

### Health Check
```http
GET /healthz
```
**Response:** 
- `200 OK` - Database connection healthy, no response body
- `503 Service Unavailable` - Database connection failed

---

### User Endpoints

#### Create User
```http
POST /v1/user
Content-Type: application/json
```

**Request Body:**
```json
{
  "email": "user@example.com",
  "password": "SecurePass123!",
  "first_name": "John",
  "last_name": "Doe"
}
```

**Response:** `201 Created`
```json
{
  "id": "uuid",
  "email": "user@example.com",
  "first_name": "John",
  "last_name": "Doe",
  "account_created": "2024-12-10T10:30:00Z",
  "account_updated": "2024-12-10T10:30:00Z"
}
```

#### Get User Information
```http
GET /v1/user/self
Authorization: Basic [base64(email:password)]
```

**Response:** `200 OK` with user details

#### Update User Information
```http
PUT /v1/user/self
Authorization: Basic [base64(email:password)]
Content-Type: application/json
```

**Request Body:**
```json
{
  "first_name": "Jane",
  "last_name": "Smith",
  "password": "NewSecurePass123!"
}
```

**Response:** `204 No Content`

---

### Product Endpoints

#### Create Product
```http
POST /v1/product
Authorization: Basic [base64(email:password)]
Content-Type: application/json
```

**Request Body:**
```json
{
  "name": "Laptop",
  "description": "High-performance laptop",
  "sku": "LAP-001",
  "manufacturer": "TechCorp",
  "quantity": 50
}
```

**Response:** `201 Created` with product details

#### Get Product
```http
GET /v1/product/{productId}
```

**Response:** `200 OK` with product details

#### Update Product (Full Update)
```http
PUT /v1/product/{productId}
Authorization: Basic [base64(email:password)]
Content-Type: application/json
```

**Response:** `204 No Content`

#### Update Product (Partial Update)
```http
PATCH /v1/product/{productId}
Authorization: Basic [base64(email:password)]
Content-Type: application/json
```

**Request Body:**
```json
{
  "quantity": 75
}
```

**Response:** `204 No Content`

#### Delete Product
```http
DELETE /v1/product/{productId}
Authorization: Basic [base64(email:password)]
```

**Response:** `204 No Content`

---

### Image Management

#### Upload Product Image
```http
POST /v1/product/{productId}/image
Authorization: Basic [base64(email:password)]
Content-Type: multipart/form-data
```

**Response:** `201 Created` with image metadata

#### Get Product Images
```http
GET /v1/product/{productId}/image
```

**Response:** `200 OK` with list of images

#### Delete Product Image
```http
DELETE /v1/product/{productId}/image/{imageId}
Authorization: Basic [base64(email:password)]
```

**Response:** `204 No Content`

## Testing

### Run All Tests
```bash
mvn test
```

### Run with Coverage Report
```bash
mvn clean test jacoco:report
```

Coverage report available at: `target/site/jacoco/index.html`

### Test Categories
- **Unit Tests:** Service layer and utility functions
- **Integration Tests:** Controller endpoints with database
- **Repository Tests:** Data access layer validation

**Current Test Coverage:** 90%+

##  Docker Commands
```bash
# Start services
docker compose up -d

# Stop services (keep data)
docker compose stop

# Stop and remove containers (keep data)
docker compose down

# Remove everything including data volumes
docker compose down -v

# View logs
docker compose logs -f db

# Check status
docker compose ps
```

## Security Features

- **Password Hashing:** Bcrypt with salt rounds
- **Authentication:** HTTP Basic Authentication
- **Authorization:** Owner-based access control for products
- **Input Validation:** Request body validation with Spring Validation
- **SQL Injection Prevention:** JPA/Hibernate parameterized queries
- **Secrets Management:** Environment variables, no hardcoded credentials

## Monitoring & Logging

### CloudWatch Integration
- Application logs streamed to CloudWatch Logs
- Custom metrics for API performance
- Error tracking and alerting

### Health Checks
- Database connectivity validation
- Application readiness checks
- Liveness probe support

## Deployment

### AWS Deployment (Production)

The application is automatically deployed to AWS using:
- **CI/CD:** GitHub Actions with Packer for AMI builds
- **Compute:** EC2 instances in Auto Scaling Groups (2-6 instances)
- **Load Balancing:** Application Load Balancer with health checks
- **Database:** RDS PostgreSQL with Multi-AZ deployment
- **Storage:** S3 for image storage
- **Monitoring:** CloudWatch for logs and metrics

See [Infrastructure Repository](https://github.com/shreya2430/infra-core) for deployment details.

## Project Structure
```
webapp/
├── src/
│   ├── main/
│   │   ├── java/com/webapp/
│   │   │   ├── config/         # AWS, Security configuration
│   │   │   ├── controller/     # REST controllers
│   │   │   ├── dto/            # Data transfer objects
│   │   │   ├── entity/         # JPA entities
│   │   │   ├── repository/     # Database repositories
│   │   │   ├── service/        # Business logic
│   │   │   └── exception/      # Custom exceptions
│   │   └── resources/
│   │       ├── application.properties
│   │       └── application-dev.properties
│   └── test/                   # Test classes
├── scripts/
│   └── setup.sh               # Deployment script
├── docker-compose.yml         # Local PostgreSQL setup
├── .env.example              # Environment variables template
├── pom.xml                   # Maven configuration
└── README.md
```

## Configuration

### Application Properties

Key configurations in `application.properties`:
```properties
# Database
spring.datasource.url=jdbc:postgresql://${DB_HOST}:${DB_PORT}/${DB_NAME}
spring.datasource.username=${DB_USER}
spring.datasource.password=${DB_PASSWORD}

# JPA/Hibernate
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=false

# AWS
cloud.aws.region.static=${AWS_REGION}
cloud.aws.s3.bucket=${AWS_S3_BUCKET_NAME}
cloud.aws.sns.topic.arn=${AWS_SNS_TOPIC_ARN}

# Logging
logging.level.root=INFO
logging.level.com.webapp=DEBUG
```

## Troubleshooting

### Database Connection Issues
```bash
# Check if PostgreSQL is running
docker compose ps

# Restart database
docker compose restart db

# Check database logs
docker compose logs db
```

### Application Won't Start
```bash
# Check if port 8080 is already in use
lsof -i :8080

# Kill process on port 8080
kill -9 $(lsof -t -i:8080)
```

### Tests Failing
```bash
# Clean and rebuild
mvn clean install -DskipTests

# Run tests with debug output
mvn test -X
```

## API Testing with curl
```bash
# Health check
curl -i http://localhost:8080/healthz

# Create user
curl -X POST http://localhost:8080/v1/user \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","password":"Test123!","first_name":"Test","last_name":"User"}'

# Get user info
curl -X GET http://localhost:8080/v1/user/self \
  -u "test@example.com:Test123!"

# Create product
curl -X POST http://localhost:8080/v1/product \
  -u "test@example.com:Test123!" \
  -H "Content-Type: application/json" \
  -d '{"name":"Laptop","description":"Gaming laptop","sku":"LAP-001","manufacturer":"Dell","quantity":10}'
```

## Contributing

This is a coursework project for CSYE 6225 - Network Structures and Cloud Computing at Northeastern University.

## License

This project is part of academic coursework and is not licensed for public use.

## Author

**Shreya Wanisha**
- GitHub: [@shreya2430](https://github.com/shreya2430) [@shreyawanisha](https://github.com/shreyawanisha)
- LinkedIn: [Shreya Wanisha](https://www.linkedin.com/in/shreya-wanisha/)

## Acknowledgments

- Northeastern University - CSYE 6225 Cloud Computing Course
- Spring Boot Documentation
- AWS Documentation

---

**Built with ❤️ for Cloud Computing**
