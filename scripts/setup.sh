#!/bin/bash

# Exit on any error
set -e

# Check if running as root
if [ "$EUID" -ne 0 ]; then
    echo "Please run as root or with sudo"
    exit 1
fi

echo "Starting application setup..."

# Configuration variables - MUST be set via environment variables
DB_NAME="${DB_NAME}"
DB_USER="${DB_USER}"
DB_PASSWORD="${DB_PASSWORD}"
DB_HOST="${DB_HOST}"
DB_PORT="${DB_PORT}"

APP_DIR="/opt/csye6225"
ZIP_FILE="${1}"

# Check if required environment variables are set
if [ -z "$DB_NAME" ] || [ -z "$DB_USER" ] || [ -z "$DB_PASSWORD" ] || [ -z "$DB_HOST" ] || [ -z "$DB_PORT" ]; then
    echo "Error: Required environment variables are not set"
    echo ""
    echo "Please set the following environment variables before running this script:"
    echo "  DB_NAME       - Database name"
    echo "  DB_USER       - Database user"
    echo "  DB_PASSWORD   - Database password"
    echo "  DB_HOST       - Database host (usually 'localhost')"
    echo "  DB_PORT       - Database port (usually '5432')"
    echo ""
    echo "Example:"
    echo "  export DB_NAME=cloud"
    echo "  export DB_USER=root"
    echo "  export DB_PASSWORD=postgres"
    echo "  export DB_HOST=localhost"
    echo "  export DB_PORT=5432"
    echo "  sudo -E bash $0 <path-to-zip-file>"
    echo ""
    exit 1
fi

# Check if ZIP file argument is provided
if [ -z "$ZIP_FILE" ]; then
    echo "Error: ZIP file path not provided"
    echo "Usage: $0 <path-to-zip-file>"
    exit 1
fi

# Check if ZIP file exists
if [ ! -f "$ZIP_FILE" ]; then
    echo "Error: ZIP file '$ZIP_FILE' not found"
    echo "Usage: $0 <path-to-zip-file>"
    exit 1
fi

# 1. Update Package Lists
echo "Step 1: Updating package lists..."
apt update -y

# 2. Upgrade System Packages
echo "Step 2: Upgrading system packages..."
apt upgrade -y

# 3. Install Required Packages
echo "Step 3: Installing required packages..."

# Install PostgreSQL
echo "Installing PostgreSQL..."
apt install -y postgresql postgresql-contrib

# Install Java JDK (required for building and running Spring Boot application)
echo "Installing Java JDK..."
apt install -y openjdk-17-jdk

# Install Maven (required for building the application)
echo "Installing Maven..."
apt install -y maven

# Install unzip (required for extracting application files)
echo "Installing unzip..."
apt install -y unzip

# Start and enable PostgreSQL service
systemctl start postgresql
systemctl enable postgresql

echo "All packages installed successfully"

# 4. Create Application Database
echo "Step 4: Creating application database and user..."

# Create database user and database
sudo -u postgres psql <<EOF
-- Create user if not exists
DO \$\$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_catalog.pg_user WHERE usename = '${DB_USER}') THEN
        CREATE USER ${DB_USER} WITH PASSWORD '${DB_PASSWORD}';
    END IF;
END
\$\$;

-- Create database if not exists
SELECT 'CREATE DATABASE ${DB_NAME}'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = '${DB_NAME}')\gexec

-- Grant privileges
GRANT ALL PRIVILEGES ON DATABASE ${DB_NAME} TO ${DB_USER};
EOF

echo "Database '${DB_NAME}' and user '${DB_USER}' created successfully"

# 5. Create Application Linux Group
echo "Step 5: Creating application group..."
if ! getent group csye6225 > /dev/null 2>&1; then
    groupadd csye6225
    echo "Group 'csye6225' created successfully"
else
    echo "Group 'csye6225' already exists"
fi

# 6. Create Application User Account
echo "Step 6: Creating application user..."
if ! id -u webappuser > /dev/null 2>&1; then
    useradd -r -g csye6225 -s /usr/sbin/nologin -d ${APP_DIR} webappuser
    echo "User 'webappuser' created successfully"
else
    echo "User 'webappuser' already exists"
fi

# 7. Deploy Application Files
echo "Step 7: Deploying application files..."

# Create application directory
mkdir -p ${APP_DIR}

# Unzip application files
echo "Extracting application files from ${ZIP_FILE}..."
unzip -o "$ZIP_FILE" -d ${APP_DIR}/

echo "Application files deployed to ${APP_DIR}/"

# Create environment variables file
echo "Creating environment variables file..."
cat > ${APP_DIR}/.env <<EOF
DB_NAME=${DB_NAME}
DB_USER=${DB_USER}
DB_PASSWORD=${DB_PASSWORD}
DB_PORT=${DB_PORT}
DB_HOST=${DB_HOST}
EOF

echo "Environment variables file created at ${APP_DIR}/.env"

# 8. Set File Permissions
echo "Step 8: Setting file permissions..."

# Set ownership to application user and group
chown -R webappuser:csye6225 ${APP_DIR}/

# Set directory permissions (rwxr-xr-x)
find ${APP_DIR}/ -type d -exec chmod 755 {} \;

# Set file permissions (rw-r--r--)
find ${APP_DIR}/ -type f -exec chmod 644 {} \;

# Make scripts and JAR files executable
find ${APP_DIR}/ -type f -name "*.sh" -exec chmod 755 {} \;
find ${APP_DIR}/ -type f -name "*.jar" -exec chmod 755 {} \;

# Protect .env file (only owner can read)
chmod 600 ${APP_DIR}/.env

echo "File permissions set successfully"

echo "=========================================="
echo "Application setup completed successfully!"
echo "=========================================="
echo "Database: ${DB_NAME}"
echo "DB User: ${DB_USER}"
echo "DB Host: ${DB_HOST}"
echo "DB Port: ${DB_PORT}"
echo "Application directory: ${APP_DIR}"
echo "Application user: webappuser"
echo "Application group: csye6225"
echo "Environment file: ${APP_DIR}/.env"
echo "=========================================="
echo ""
echo "To run your application:"
echo "1. Build the application:"
echo "   cd ${APP_DIR}"
echo "   sudo -u webappuser bash -c 'source ${APP_DIR}/.env && ./mvnw clean package'"
echo ""
echo "2. Run the application as webappuser:"
echo "   sudo -u webappuser bash -c 'source ${APP_DIR}/.env && java -jar ${APP_DIR}/target/*.jar'"
echo ""
echo "Note: Application runs as 'webappuser' (not root) for security"
echo "=========================================="