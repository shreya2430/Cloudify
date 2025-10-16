#!/bin/bash

set -e
set -x

echo "======================================"
echo "Starting Packer AMI Setup"
echo "======================================"

# Database configuration from Packer environment variables
DB_NAME="${DB_NAME}"
DB_USER="${DB_USER}"
DB_PASSWORD="${DB_PASSWORD}"

if [ -z "$DB_NAME" ] || [ -z "$DB_USER" ] || [ -z "$DB_PASSWORD" ]; then
    echo "ERROR: Database environment variables not set!"
    echo "DB_NAME, DB_USER, and DB_PASSWORD must be provided"
    exit 1
fi

echo "Database will be configured with:"
echo "  Name: $DB_NAME"
echo "  User: $DB_USER"
echo "  Password: [REDACTED]"

# Update system packages
echo "Step 1: Updating system packages..."
sudo apt-get update -y

# Install Java 21
echo "Step 2: Installing Java 21..."
sudo apt-get install -y openjdk-21-jdk
java -version

# Install PostgreSQL
echo "Step 3: Installing PostgreSQL..."
sudo apt-get install -y postgresql postgresql-contrib
sudo systemctl start postgresql
sudo systemctl enable postgresql

# Wait for PostgreSQL
echo "Step 4: Waiting for PostgreSQL..."
until sudo -u postgres psql -c '\q' 2>/dev/null; do
  sleep 2
done
echo "PostgreSQL ready"

# Configure database - SIMPLIFIED
echo "Step 5: Configuring PostgreSQL database..."
sudo -u postgres psql <<EOF
CREATE USER ${DB_USER} WITH PASSWORD '${DB_PASSWORD}';
ALTER USER ${DB_USER} WITH PASSWORD '${DB_PASSWORD}';
DROP DATABASE IF EXISTS ${DB_NAME};
CREATE DATABASE ${DB_NAME} OWNER ${DB_USER};
GRANT ALL PRIVILEGES ON DATABASE ${DB_NAME} TO ${DB_USER};
EOF

sudo -u postgres psql -d ${DB_NAME} <<EOF
GRANT ALL ON SCHEMA public TO ${DB_USER};
ALTER SCHEMA public OWNER TO ${DB_USER};
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO ${DB_USER};
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO ${DB_USER};
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO ${DB_USER};
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO ${DB_USER};
EOF

echo "Database configured"

# Configure PostgreSQL authentication
echo "Step 6: Configuring PostgreSQL authentication..."
PG_HBA_FILE=$(find /etc/postgresql -name pg_hba.conf 2>/dev/null | head -n 1)
sudo cp "$PG_HBA_FILE" "$PG_HBA_FILE.backup"
sudo sed -i -E 's/^(local[[:space:]]+all[[:space:]]+all[[:space:]]+)peer$/\1md5/' "$PG_HBA_FILE"
sudo sed -i -E 's/^(local[[:space:]]+all[[:space:]]+all[[:space:]]+)ident$/\1md5/' "$PG_HBA_FILE"

if ! grep -Eq '^[[:space:]]*host[[:space:]]+all[[:space:]]+all[[:space:]]+127\.0\.0\.1/32[[:space:]]+md5' "$PG_HBA_FILE"; then
  echo "host all all 127.0.0.1/32 md5" | sudo tee -a "$PG_HBA_FILE" >/dev/null
fi

sudo systemctl restart postgresql

# Wait for restart
sleep 3
until sudo -u postgres psql -c '\q' 2>/dev/null; do
  sleep 2
done

# Create csye6225 user and group
echo "Step 7: Creating csye6225 group and user..."
sudo groupadd -f csye6225
sudo useradd -r -g csye6225 -s /usr/sbin/nologin -m -d /opt/csye6225 csye6225 2>/dev/null || true

# Setup application
echo "Step 8: Setting up application..."
sudo mkdir -p /opt/csye6225
sudo cp /tmp/webapp.jar /opt/csye6225/webapp.jar
sudo chown csye6225:csye6225 /opt/csye6225/webapp.jar
sudo chmod 500 /opt/csye6225/webapp.jar

# Create environment file - WRITE DIRECTLY
echo "Step 9: Creating environment file..."
echo "DB_HOST=localhost" | sudo tee /opt/csye6225/webapp.env > /dev/null
echo "DB_PORT=5432" | sudo tee -a /opt/csye6225/webapp.env > /dev/null
echo "DB_NAME=${DB_NAME}" | sudo tee -a /opt/csye6225/webapp.env > /dev/null
echo "DB_USER=${DB_USER}" | sudo tee -a /opt/csye6225/webapp.env > /dev/null
echo "DB_PASSWORD=${DB_PASSWORD}" | sudo tee -a /opt/csye6225/webapp.env > /dev/null

sudo chown csye6225:csye6225 /opt/csye6225/webapp.env
sudo chmod 400 /opt/csye6225/webapp.env

# Install systemd service
echo "Step 10: Installing systemd service..."
sudo cp /tmp/webapp.service /etc/systemd/system/webapp.service
sudo systemctl daemon-reload
sudo systemctl enable webapp.service

# Cleanup
echo "Step 11: Cleanup..."
sudo rm -f /tmp/webapp.jar /tmp/webapp.service

# Remove git
echo "Step 12: Removing git..."
sudo apt-get remove -y git 2>/dev/null || true
sudo apt-get autoremove -y

echo "======================================"
echo "Packer AMI Setup Complete!"
echo "======================================"