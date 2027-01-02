variable "region" {
  type    = string
  default = "ap-south-1" # Mumbai
}

variable "instance_type" {
  type        = string
  description = "Needs at least 4 GB of memory"
  default     = "t3a.medium"
}

variable "domain" {
  type        = string
  description = "Points to the server, for example trips.example.com"
}

variable "github_repository" {
  type        = string
  description = "owner/name"
}

variable "monthly_budget_usd" {
  type    = string
  default = "40"
}

variable "alert_email" {
  type        = string
  description = "Gets the alarms and the warning about costs. Amazon asks it to confirm twice."
}
