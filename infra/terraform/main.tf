data "aws_vpc" "default" {
  default = true
}

data "aws_ami" "ubuntu_24_04" {
  most_recent = true
  owners      = ["099720109477"] # Canonical

  filter {
    name   = "name"
    values = ["ubuntu/images/hvm-ssd-gp3/ubuntu-noble-24.04-amd64-server-*"]
  }

  filter {
    name   = "virtualization-type"
    values = ["hvm"]
  }
}

# Generate SSH Key Pair locally and register with AWS EC2
resource "tls_private_key" "ec2_ssh" {
  algorithm = "ED25519"
}

resource "aws_key_pair" "order_engine_key" {
  key_name   = "order-engine-deployer-key"
  public_key = tls_private_key.ec2_ssh.public_key_openssh
}

resource "local_sensitive_file" "private_key_pem" {
  content         = tls_private_key.ec2_ssh.private_key_openssh
  filename        = "${path.module}/order-engine-key.pem"
  file_permission = "0600"
}

# Minimal Security Group (zero NAT Gateways or Load Balancers -> low cost)
resource "aws_security_group" "order_engine_sg" {
  name        = "order-engine-ec2-sg"
  description = "Security group for Distributed Order Engine EC2 host"
  vpc_id      = data.aws_vpc.default.id

  ingress {
    description = "SSH access"
    from_port   = 22
    to_port     = 22
    protocol    = "tcp"
    cidr_blocks = [var.allowed_ssh_cidr]
  }

  ingress {
    description = "API Gateway HTTP"
    from_port   = 8080
    to_port     = 8080
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    description = "Grafana Dashboard"
    from_port   = 3000
    to_port     = 3000
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    description = "Prometheus UI"
    from_port   = 9090
    to_port     = 9090
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  egress {
    description = "Allow all outbound traffic (Docker Hub pulls, apt)"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name = "order-engine-sg"
  }
}

resource "aws_instance" "order_engine_host" {
  ami                         = data.aws_ami.ubuntu_24_04.id
  instance_type               = var.instance_type
  key_name                    = aws_key_pair.order_engine_key.key_name
  vpc_security_group_ids      = [aws_security_group.order_engine_sg.id]
  associate_public_ip_address = true

  root_block_device {
    volume_size           = 30
    volume_type           = "gp3"
    delete_on_termination = true
  }

  user_data = file("${path.module}/user_data.sh.tftpl")

  tags = {
    Name = "distributed-order-engine-host"
  }
}