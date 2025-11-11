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

# Install CloudWatch Agent
echo "Step 6: Installing CloudWatch Agent..."
wget https://amazoncloudwatch-agent.s3.amazonaws.com/ubuntu/amd64/latest/amazon-cloudwatch-agent.deb
sudo dpkg -i -E ./amazon-cloudwatch-agent.deb
rm -f ./amazon-cloudwatch-agent.deb

# Copy CloudWatch config to the right location
sudo mkdir -p /opt/aws/amazon-cloudwatch-agent/etc
sudo cp /tmp/cloudwatch-config.json /opt/aws/amazon-cloudwatch-agent/etc/cloudwatch-config.json
sudo chown root:root /opt/aws/amazon-cloudwatch-agent/etc/cloudwatch-config.json
sudo chmod 644 /opt/aws/amazon-cloudwatch-agent/etc/cloudwatch-config.json

# Create logs directory for application
sudo mkdir -p /opt/csye6225/logs
sudo chown csye6225:csye6225 /opt/csye6225/logs
sudo chmod 755 /opt/csye6225/logs

# ========== NEW: Install AWS CLI v2 ==========
echo "Step 6.5: Installing AWS CLI v2..."
sudo apt-get install -y unzip curl
curl "https://awscli.amazonaws.com/awscli-exe-linux-x86_64.zip" -o "awscliv2.zip"
unzip awscliv2.zip
sudo ./aws/install
aws --version
rm -rf awscliv2.zip aws/
echo "AWS CLI v2 installed successfully"
# ============================================

# Cleanup
echo "Step 7: Cleanup..."
sudo rm -f /tmp/webapp.jar /tmp/webapp.service

# Remove git
echo "Step 8: Removing git..."
sudo apt-get remove -y git 2>/dev/null || true
sudo apt-get autoremove -y

echo "======================================"
echo "Packer AMI Setup Complete!"
echo "======================================"