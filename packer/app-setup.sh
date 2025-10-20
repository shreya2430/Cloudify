#!/bin/bash

set -e
set -x

echo "======================================"
echo "Starting Packer AMI Setup"
echo "======================================"

# Update system packages
echo "Step 1: Updating system packages..."
sudo apt-get update -y

# Install Java 21
echo "Step 2: Installing Java 21..."
sudo apt-get install -y openjdk-21-jdk
java -version

# Create csye6225 user and group
echo "Step 3: Creating csye6225 group and user..."
sudo groupadd -f csye6225
sudo useradd -r -g csye6225 -s /usr/sbin/nologin -m -d /opt/csye6225 csye6225 2>/dev/null || true

# Setup application
echo "Step 4: Setting up application..."
sudo mkdir -p /opt/csye6225
sudo cp /tmp/webapp.jar /opt/csye6225/webapp.jar
sudo chown csye6225:csye6225 /opt/csye6225/webapp.jar
sudo chmod 500 /opt/csye6225/webapp.jar

# Note: Environment file will be created by EC2 user data at instance launch

# Install systemd service
echo "Step 5: Installing systemd service..."
sudo cp /tmp/webapp.service /etc/systemd/system/webapp.service
sudo systemctl daemon-reload
sudo systemctl enable webapp.service

# Cleanup
echo "Step 6: Cleanup..."
sudo rm -f /tmp/webapp.jar /tmp/webapp.service

# Remove git
echo "Step 7: Removing git..."
sudo apt-get remove -y git 2>/dev/null || true
sudo apt-get autoremove -y

echo "======================================"
echo "Packer AMI Setup Complete!"
echo "======================================"