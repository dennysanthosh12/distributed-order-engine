variable "aws_region" {
  description = "AWS region to deploy into (e.g., ap-south-1 for Mumbai, us-east-1 for N. Virginia)"
  type        = string
  default     = "ap-south-1"
}

variable "instance_type" {
  description = "EC2 instance type"
  type        = string
  default     = "c6a.large"
}

variable "allowed_ssh_cidr" {
  description = "Your public IP CIDR for SSH access (e.g., 203.0.113.10/32). Defaults to 0.0.0.0/0."
  type        = string
  default     = "0.0.0.0/0"
}