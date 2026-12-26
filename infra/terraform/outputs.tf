output "public_ip" {
  description = "Point the domain's A record here"
  value       = aws_eip.server.public_ip
}

output "instance_id" {
  description = "GitHub Actions variable AWS_INSTANCE_ID"
  value       = aws_instance.server.id
}

output "deploy_role_arn" {
  description = "GitHub Actions variable AWS_DEPLOY_ROLE"
  value       = aws_iam_role.deploy.arn
}
