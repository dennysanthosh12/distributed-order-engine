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

locals {
  vpc_id    = "vpc-01e998b642b5aab9e"
  subnet_id = "subnet-01aff5c5410bb636f"
}

# Register your permanent local ED25519 public key with AWS EC2
resource "aws_key_pair" "order_engine_key" {
  key_name   = "order-engine-deployer-key"
  public_key = file("${path.module}/order-engine-key.pub")
}

# Security Group
resource "aws_security_group" "order_engine_sg" {
  name        = "order-engine-ec2-sg"
  description = "Security group for Distributed Order Engine EC2 host"
  vpc_id      = local.vpc_id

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
    description = "Allow all outbound traffic"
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
  subnet_id                   = local.subnet_id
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