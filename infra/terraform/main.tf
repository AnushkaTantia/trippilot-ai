# One small server that runs the production Compose stack. See docs/deployment.md.

terraform {
  required_version = ">= 1.9"
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }
}

provider "aws" {
  region = var.region
  default_tags {
    tags = { Project = "trippilot" }
  }
}

data "aws_caller_identity" "current" {}

data "aws_ssm_parameter" "amazon_linux" {
  name = "/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-x86_64"
}

locals {
  env_parameter     = "/trippilot/env"
  env_parameter_arn = "arn:aws:ssm:${var.region}:${data.aws_caller_identity.current.account_id}:parameter${local.env_parameter}"
}

# --- Network: only web traffic comes in. Administration goes through SSM, so there is no SSH port.

data "aws_vpc" "default" {
  default = true
}

resource "aws_security_group" "web" {
  name        = "trippilot-web"
  description = "HTTP and HTTPS from anywhere"
  vpc_id      = data.aws_vpc.default.id
}

resource "aws_vpc_security_group_ingress_rule" "web" {
  for_each          = toset(["80", "443"])
  security_group_id = aws_security_group.web.id
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "tcp"
  from_port         = tonumber(each.value)
  to_port           = tonumber(each.value)
}

resource "aws_vpc_security_group_egress_rule" "all" {
  security_group_id = aws_security_group.web.id
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "-1"
}

# --- Server

resource "aws_iam_role" "server" {
  name = "trippilot-server"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sts:AssumeRole"
      Principal = { Service = "ec2.amazonaws.com" }
    }]
  })
}

resource "aws_iam_role_policy_attachment" "ssm" {
  role       = aws_iam_role.server.name
  policy_arn = "arn:aws:iam::aws:policy/AmazonSSMManagedInstanceCore"
}

# The secrets are created by hand, so that they never appear in Terraform's state.
resource "aws_iam_role_policy" "read_env" {
  name = "read-env"
  role = aws_iam_role.server.id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect   = "Allow"
      Action   = "ssm:GetParameter"
      Resource = local.env_parameter_arn
    }]
  })
}

resource "aws_iam_instance_profile" "server" {
  name = "trippilot-server"
  role = aws_iam_role.server.name
}

resource "aws_instance" "server" {
  ami                    = data.aws_ssm_parameter.amazon_linux.value
  instance_type          = var.instance_type
  iam_instance_profile   = aws_iam_instance_profile.server.name
  vpc_security_group_ids = [aws_security_group.web.id]

  user_data = templatefile("${path.module}/server-setup.sh.tftpl", {
    region        = var.region
    repository    = var.github_repository
    domain        = var.domain
    env_parameter = local.env_parameter
  })

  metadata_options {
    http_tokens                 = "required"
    http_put_response_hop_limit = 1 # Containers cannot use the server's permissions
  }

  root_block_device {
    volume_size = 30
    volume_type = "gp3"
    encrypted   = true
    tags        = { Backup = "trippilot" }
  }

  lifecycle {
    # A newer image or setup script must not replace the server and its database by surprise.
    ignore_changes = [ami, user_data]
  }

  tags = { Name = "trippilot" }
}

resource "aws_eip" "server" {
  instance = aws_instance.server.id
}

# --- Backups: a daily snapshot of the disk, kept for a week

resource "aws_iam_role" "backup" {
  name = "trippilot-backup"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sts:AssumeRole"
      Principal = { Service = "dlm.amazonaws.com" }
    }]
  })
}

resource "aws_iam_role_policy_attachment" "backup" {
  role       = aws_iam_role.backup.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AWSDataLifecycleManagerServiceRole"
}

resource "aws_dlm_lifecycle_policy" "daily" {
  description        = "Daily TripPilot backup"
  execution_role_arn = aws_iam_role.backup.arn
  state              = "ENABLED"

  policy_details {
    resource_types = ["VOLUME"]
    target_tags    = { Backup = "trippilot" }

    schedule {
      name = "daily"
      create_rule {
        interval      = 24
        interval_unit = "HOURS"
        times         = ["20:30"] # 02:00 in India
      }
      retain_rule {
        count = 7
      }
    }
  }
}

# --- Cost: an email before the bill becomes a surprise

resource "aws_budgets_budget" "monthly" {
  name         = "trippilot-monthly"
  budget_type  = "COST"
  limit_amount = var.monthly_budget_usd
  limit_unit   = "USD"
  time_unit    = "MONTHLY"

  notification {
    comparison_operator        = "GREATER_THAN"
    threshold                  = 80
    threshold_type             = "PERCENTAGE"
    notification_type          = "FORECASTED"
    subscriber_email_addresses = [var.alert_email]
  }
}

# --- Alarms: an email when the website does not answer from outside, or the server itself is broken.
# What goes wrong inside, TripPilot tells by itself. See "Monitoring" in docs/deployment.md.

# Amazon measures websites from around the world and keeps the results in Virginia.
provider "aws" {
  alias  = "virginia"
  region = "us-east-1"
  default_tags {
    tags = { Project = "trippilot" }
  }
}

resource "aws_route53_health_check" "website" {
  type              = "HTTPS"
  fqdn              = var.domain
  port              = 443
  resource_path     = "/api/v1/status"
  request_interval  = 30
  failure_threshold = 3
  tags              = { Name = "trippilot" }
}

resource "aws_sns_topic" "website_alarm" {
  provider = aws.virginia
  name     = "trippilot-website-alarm"
}

resource "aws_sns_topic_subscription" "website_alarm" {
  provider  = aws.virginia
  topic_arn = aws_sns_topic.website_alarm.arn
  protocol  = "email"
  endpoint  = var.alert_email
}

resource "aws_cloudwatch_metric_alarm" "website" {
  provider            = aws.virginia
  alarm_name          = "trippilot-website"
  alarm_description   = "TripPilot does not answer, or its database or emails do not work"
  namespace           = "AWS/Route53"
  metric_name         = "HealthCheckStatus"
  dimensions          = { HealthCheckId = aws_route53_health_check.website.id }
  statistic           = "Minimum"
  comparison_operator = "LessThanThreshold"
  threshold           = 1
  period              = 60
  evaluation_periods  = 3
  treat_missing_data  = "breaching"
  alarm_actions       = [aws_sns_topic.website_alarm.arn]
  ok_actions          = [aws_sns_topic.website_alarm.arn]
}

resource "aws_sns_topic" "server_alarm" {
  name = "trippilot-server-alarm"
}

resource "aws_sns_topic_subscription" "server_alarm" {
  topic_arn = aws_sns_topic.server_alarm.arn
  protocol  = "email"
  endpoint  = var.alert_email
}

resource "aws_cloudwatch_metric_alarm" "server" {
  alarm_name          = "trippilot-server"
  alarm_description   = "The server does not pass the checks of Amazon"
  namespace           = "AWS/EC2"
  metric_name         = "StatusCheckFailed"
  dimensions          = { InstanceId = aws_instance.server.id }
  statistic           = "Maximum"
  comparison_operator = "GreaterThanThreshold"
  threshold           = 0
  period              = 60
  evaluation_periods  = 5
  treat_missing_data  = "breaching"
  alarm_actions       = [aws_sns_topic.server_alarm.arn]
  ok_actions          = [aws_sns_topic.server_alarm.arn]
}

# --- GitHub Actions may deploy from the main branch, without a stored AWS key

resource "aws_iam_openid_connect_provider" "github" {
  url            = "https://token.actions.githubusercontent.com"
  client_id_list = ["sts.amazonaws.com"]
}

resource "aws_iam_role" "deploy" {
  name = "trippilot-deploy"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sts:AssumeRoleWithWebIdentity"
      Principal = { Federated = aws_iam_openid_connect_provider.github.arn }
      Condition = {
        StringEquals = {
          "token.actions.githubusercontent.com:aud" = "sts.amazonaws.com"
          "token.actions.githubusercontent.com:sub" = "repo:${var.github_repository}:ref:refs/heads/main"
        }
      }
    }]
  })
}

resource "aws_iam_role_policy" "deploy" {
  name = "run-deploy-script"
  role = aws_iam_role.deploy.id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect = "Allow"
        Action = "ssm:SendCommand"
        Resource = [
          aws_instance.server.arn,
          "arn:aws:ssm:${var.region}::document/AWS-RunShellScript",
        ]
      },
      {
        Effect   = "Allow"
        Action   = "ssm:GetCommandInvocation"
        Resource = "*"
      },
    ]
  })
}
