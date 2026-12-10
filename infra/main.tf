terraform {
  required_version = ">= 1.6"
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
}

provider "aws" {
  region = var.aws_region
}

variable "aws_region" {
  type    = string
  default = "ap-south-1"
}

variable "project" {
  type    = string
  default = "ledgerlens"
}

resource "aws_s3_bucket" "policy_docs" {
  bucket_prefix = "${var.project}-policy-docs-"
}

# TODO: EC2 instance for the Spring Boot API, RDS PostgreSQL with pgvector,
# API Gateway in front of EC2, Lambda ingestion trigger on S3 ObjectCreated,
# SageMaker endpoint for anomaly scoring, CloudWatch alarms.
