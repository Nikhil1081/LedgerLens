variable "aws_region" {
  type    = string
  default = "ap-south-1"
}

variable "project" {
  type    = string
  default = "ledgerlens"
}

variable "db_password" {
  description = "Master password for the RDS PostgreSQL instance (pass via TF_VAR_db_password)."
  type        = string
  sensitive   = true
}

variable "jwt_secret" {
  description = "HS256 signing secret for API tokens, at least 32 characters."
  type        = string
  sensitive   = true
  validation {
    condition     = length(var.jwt_secret) >= 32
    error_message = "jwt_secret must be at least 32 characters."
  }
}

variable "admin_password" {
  description = "Password for the bootstrap 'admin' user created on first start."
  type        = string
  sensitive   = true
}

variable "app_jar_path" {
  description = "Path to the Spring Boot jar built by `mvn -f backend/pom.xml package`."
  type        = string
  default     = "../backend/target/ledgerlens.jar"
}

variable "lambda_zip_path" {
  description = "Path to the ingestion Lambda bundle built by ingestion/build_lambda.sh."
  type        = string
  default     = "../ingestion/dist/ingestion.zip"
}

variable "bedrock_model_id" {
  description = "Bedrock chat model (or inference profile) enabled for this account and region."
  type        = string
  default     = "anthropic.claude-3-5-sonnet-20240620-v1:0"
}

variable "bedrock_embedding_model_id" {
  type    = string
  default = "amazon.titan-embed-text-v2:0"
}

variable "ec2_instance_type" {
  type    = string
  default = "t3.small"
}

variable "db_instance_class" {
  type    = string
  default = "db.t4g.micro"
}

variable "allowed_ssh_cidr" {
  description = "CIDR allowed to SSH to the API instance. Leave empty to disable SSH (use SSM Session Manager)."
  type        = string
  default     = ""
}

variable "enable_anomaly_endpoint" {
  description = "Create the SageMaker real-time endpoint. Billed per hour: set false after each demo."
  type        = bool
  default     = false
}

variable "anomaly_model_s3_key" {
  description = "Key of model.tar.gz in the artifacts bucket (uploaded by ml/train_anomaly.py --upload)."
  type        = string
  default     = "models/anomaly/model.tar.gz"
}

variable "sklearn_image_tag" {
  description = "SageMaker scikit-learn container tag; must match the scikit-learn version used for training."
  type        = string
  default     = "1.2-1-cpu-py3"
}

variable "sagemaker_instance_type" {
  type    = string
  default = "ml.t2.medium"
}

variable "alarm_email" {
  description = "Optional email for CloudWatch alarm notifications (confirm the SNS subscription email)."
  type        = string
  default     = ""
}
