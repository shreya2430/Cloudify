packer {
  required_plugins {
    amazon = {
      version = ">= 1.2.8"
      source  = "github.com/hashicorp/amazon"
    }
  }
}

variable "aws_region" {
  type        = string
  description = "AWS region where AMI will be built"
}

variable "subnet_id" {
  type        = string
  description = "Subnet ID where Packer will launch the build instance"
}

variable "ami_users" {
  type        = list(string)
  description = "List of AWS account IDs to share the AMI with"
  default     = []
}

variable "instance_type" {
  type    = string
  default = "t2.micro"
}

variable "ami_prefix" {
  type    = string
  default = "csye6225"
}

variable "ssh_username" {
  type    = string
  default = "ubuntu"
}

# Database configuration variables
variable "db_name" {
  type        = string
  description = "PostgreSQL database name"
  default     = "csye6225"
}

variable "db_user" {
  type        = string
  description = "PostgreSQL database user"
  default     = "csye6225"
}

variable "db_password" {
  type        = string
  description = "PostgreSQL database password"
  sensitive   = true
  default     = "csye6225"
}

# Data source to get latest Ubuntu 24.04 LTS AMI dynamically
data "amazon-ami" "ubuntu" {
  filters = {
    name                = "ubuntu/images/hvm-ssd-gp3/ubuntu-noble-24.04-amd64-server-*"
    root-device-type    = "ebs"
    virtualization-type = "hvm"
  }
  most_recent = true
  owners      = ["099720109477"]
  region      = var.aws_region
}

source "amazon-ebs" "ubuntu" {
  ami_name        = "${var.ami_prefix}-${formatdate("YYYY-MM-DD-hhmm", timestamp())}"
  ami_description = "AMI for CSYE 6225 Web Application"
  instance_type   = var.instance_type
  region          = var.aws_region
  ami_users       = var.ami_users

  # Use data source for latest Ubuntu 24.04 LTS
  source_ami   = data.amazon-ami.ubuntu.id
  ssh_username = var.ssh_username
  subnet_id    = var.subnet_id

  # Temporary instance disk during build
  launch_block_device_mappings {
    device_name           = "/dev/sda1"
    volume_size           = 25
    volume_type           = "gp2"
    delete_on_termination = true
  }

  # Final AMI disk configuration
  ami_block_device_mappings {
    device_name           = "/dev/sda1"
    volume_size           = 25
    volume_type           = "gp2"
    delete_on_termination = true
  }
}

build {
  sources = ["source.amazon-ebs.ubuntu"]

  # Upload application JAR file
  provisioner "file" {
    source      = "target/healthz_check-0.0.1-SNAPSHOT.jar"
    destination = "/tmp/webapp.jar"
  }

  # Upload systemd service file
  provisioner "file" {
    source      = "packer/webapp.service"
    destination = "/tmp/webapp.service"
  }

  # Pass database configuration to setup script
  provisioner "shell" {
    script = "packer/app-setup.sh"
    environment_vars = [
      "DB_NAME=${var.db_name}",
      "DB_USER=${var.db_user}",
      "DB_PASSWORD=${var.db_password}"
    ]
  }
}