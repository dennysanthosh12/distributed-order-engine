output "ec2_public_ip" {
  description = "Public IPv4 address of the c6a.large EC2 instance"
  value       = aws_instance.order_engine_host.public_ip
}

output "ssh_command" {
  description = "Command to SSH into the EC2 instance"
  value       = "ssh -i infra/terraform/order-engine-key ubuntu@${aws_instance.order_engine_host.public_ip}"
}

output "api_gateway_url" {
  description = "API Gateway base URL"
  value       = "http://${aws_instance.order_engine_host.public_ip}:8080"
}

output "grafana_url" {
  description = "Grafana dashboard URL"
  value       = "http://${aws_instance.order_engine_host.public_ip}:3000"
}