#!/bin/bash

# Exit on any error
set -e

# Check if running as root
if [ "$EUID" -ne 0 ]; then
    echo "Please run as root or with sudo"
    exit 1
fi

echo "Starting application setup..."

APP_DIR="/opt/csye6225"
ZIP_FILE="${1}"
ENV_FILE="${2}"

# Check if ZIP file argument is provided
if [ -z "$ZIP_FILE" ]; then
    echo "Error: ZIP file path not provided"
    echo "Usage: $0 <path-to-zip-file> <path-to-env-file>"
    echo ""
    echo "Example:"
    echo "  sudo bash $0 /tmp/webapp.zip /tmp/.env"
    exit 1
fi

# Check if ENV file argument is provided
if [ -z "$ENV_FILE" ]; then
    echo "Error: .env file path not provided"
    echo "Usage: $0 <path-to-zip-file> <path-to-env-file>"
    echo ""
    echo "Example:"
    echo "  sudo bash $0 /tmp/webapp.zip /tmp/.env"
    exit 1
fi

# Check if ZIP file exists
if [ ! -f "$ZIP_FILE" ]; then
    echo "Error: ZIP file '$ZIP_FILE' not found"
    exit 1
fi

# Check if ENV file exists
if [ ! -f "$ENV_FILE" ]; then
    echo "Error: .env file '$ENV_FILE' not found"
    exit 1
fi

# Load environment variables from .env file
echo "Loading environment variables from $ENV_FILE..."
set -a  # Automatically export all variables
source "$ENV_FILE"
set +a  # Stop auto-exporting

# Validate required environment variables
if [ -z "$DB_NAME" ] || [ -z "$DB_USER" ] || [ -z "$DB_PASSWORD" ] || [ -z "$DB_HOST" ] || [ -z "$DB_PORT" ]; then
    echo "Error: Required environment variables missing in .env file"
    echo ""
    echo "Your .env file must contain:"
    echo "DB_NAME,DB_USER,DB_PASSWORD,DB_HOST,DB_PORT"
    exit 1
fi

echo "Environment variables loaded successfully"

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

# Install Java JDK 21 (required for building and running Spring Boot application)
echo "Installing Java JDK 21..."
apt install -y openjdk-21-jdk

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

# Grant schema permissions (must connect to the specific database)
sudo -u postgres psql -d ${DB_NAME} <<EOF
GRANT ALL ON SCHEMA public TO ${DB_USER};
ALTER SCHEMA public OWNER TO ${DB_USER};
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO ${DB_USER};
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO ${DB_USER};
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO ${DB_USER};
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO ${DB_USER};
EOF

# Configure PostgreSQL to allow password authentication
echo "Configuring PostgreSQL authentication..."
PG_VERSION=$(sudo -u postgres psql -t -c "SHOW server_version;" | cut -d'.' -f1 | xargs)
PG_HBA_FILE="/etc/postgresql/${PG_VERSION}/main/pg_hba.conf"

# Backup original pg_hba.conf
cp "$PG_HBA_FILE" "${PG_HBA_FILE}.backup"

# Add/modify local connections to use md5 authentication
sed -i "s/local   all             all                                     peer/local   all             all                                     md5/" "$PG_HBA_FILE"

# Restart PostgreSQL to apply changes
systemctl restart postgresql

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

# Copy environment variables file to application directory
echo "Copying environment variables file..."
cp "$ENV_FILE" ${APP_DIR}/.env

echo "Environment variables file copied to ${APP_DIR}/.env"

# 8. Set File Permissions
echo "Step 8: Setting file permissions..."

# Set ownership to application user and group
chown -R webappuser:csye6225 ${APP_DIR}/

# Set directory permissions (rwxr-xr-x)
find ${APP_DIR}/ -type d -exec chmod 755 {} \;

# Set file permissions (rw-r--r--)
find ${APP_DIR}/ -type f -exec chmod 644 {} \;

# Make scripts executable
find ${APP_DIR}/ -type f -name "*.sh" -exec chmod 755 {} \;

# Make Maven wrapper executable if it exists
if [ -f "${APP_DIR}/mvnw" ]; then
    chmod 755 ${APP_DIR}/mvnw
fi

# .env file should be readable by webappuser
chmod 640 ${APP_DIR}/.env
chown webappuser:csye6225 ${APP_DIR}/.env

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

# 9. Start Application
echo ""
echo "Step 9: Starting application..."

# Find the webapp directory (where pom.xml is located)
if [ -f "${APP_DIR}/pom.xml" ]; then
    WEBAPP_DIR="${APP_DIR}"
else
    echo "Error: Could not find pom.xml in ${APP_DIR}"
    echo "Directory structure:"
    ls -la ${APP_DIR}/
    exit 1
fi

echo "Found pom.xml in: $WEBAPP_DIR"

# Change to webapp directory
cd ${WEBAPP_DIR}

# Run the application as webappuser with environment variables
echo "Starting Spring Boot application with Maven..."
echo "Loading environment variables from ${APP_DIR}/.env"

sudo -E -u webappuser bash -c "
    cd ${WEBAPP_DIR}
    mvn spring-boot:run
"