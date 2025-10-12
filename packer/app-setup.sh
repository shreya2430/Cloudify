#!/bin/bash

set -e  # Exit on any error
set -x  # Print commands for debugging

echo "======================================"
echo "Starting Packer AMI Setup"
echo "======================================"

# Update system packages
echo "Step 1: Updating system packages..."
sudo apt-get update -y

# Install Java 21 (required for Spring Boot)
echo "Step 2: Installing Java 21..."
sudo apt-get install -y openjdk-21-jdk

# Verify Java installation
java -version

# Install PostgreSQL
echo "Step 3: Installing PostgreSQL..."
sudo apt-get install -y postgresql postgresql-contrib

# Start PostgreSQL service
sudo systemctl start postgresql
sudo systemctl enable postgresql

echo "PostgreSQL installed and started"

# Create csye6225 group
echo "Step 4: Creating csye6225 group..."
if ! getent group csye6225 > /dev/null 2>&1; then
    sudo groupadd csye6225
    echo "Group 'csye6225' created successfully"
else
    echo "Group 'csye6225' already exists"
fi

# Create csye6225 user with no login shell
echo "Step 5: Creating csye6225 user..."
if ! id -u csye6225 > /dev/null 2>&1; then
    sudo useradd -r -g csye6225 -s /usr/sbin/nologin -m -d /opt/csye6225 csye6225
    echo "User 'csye6225' created successfully"
else
    echo "User 'csye6225' already exists"
fi

# Create application directory
echo "Step 6: Setting up application directory..."
sudo mkdir -p /opt/csye6225
sudo chown csye6225:csye6225 /opt/csye6225

# Copy JAR file to application directory
echo "Step 7: Copying application JAR..."
sudo cp /tmp/webapp.jar /opt/csye6225/webapp.jar
sudo chown csye6225:csye6225 /opt/csye6225/webapp.jar
sudo chmod 500 /opt/csye6225/webapp.jar

# Copy systemd service file
echo "Step 8: Installing systemd service..."
sudo cp /tmp/webapp.service /etc/systemd/system/webapp.service
sudo chown root:root /etc/systemd/system/webapp.service
sudo chmod 644 /etc/systemd/system/webapp.service

# Reload systemd and enable service
echo "Step 9: Enabling webapp service..."
sudo systemctl daemon-reload
sudo systemctl enable webapp.service

echo "Systemd service 'webapp' enabled"

# Clean up temporary files
echo "Step 10: Cleaning up..."
sudo rm -f /tmp/webapp.jar /tmp/webapp.service

# Remove git if installed (grading requirement)
echo "Step 11: Removing git..."
if command -v git &> /dev/null; then
    echo "Git found, removing..."
    sudo apt-get remove -y git
    sudo apt-get autoremove -y
    echo "Git removed successfully"
else
    echo "Git not installed, skipping removal"
fi

# Verify git is not installed
if ! command -v git &> /dev/null; then
    echo "Verified: git is not installed ✓"
else
    echo "Warning: git is still installed!"
    exit 1
fi

# Configure PostgreSQL to start on boot (already done above, but ensuring)
sudo systemctl enable postgresql

echo "======================================"
echo "Packer AMI Setup Complete!"
echo "======================================"
echo "Java Version:"
java -version
echo ""
echo "PostgreSQL Status:"
sudo systemctl status postgresql --no-pager || true
echo ""
echo "Git Status:"
which git || echo "Git not found (as expected)"
echo ""
echo "Application user: csye6225"
echo "Application group: csye6225"
echo "Application directory: /opt/csye6225"
echo "JAR location: /opt/csye6225/webapp.jar"
echo "Service: webapp.service (enabled, but not started)"
echo "======================================"