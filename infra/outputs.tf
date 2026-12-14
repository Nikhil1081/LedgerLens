output "api_url" {
  description = "Public HTTPS URL of the app (UI at /, API under /api)."
  value       = aws_apigatewayv2_stage.default.invoke_url
}

output "policy_bucket" {
  value = aws_s3_bucket.policy_docs.id
}

output "artifacts_bucket" {
  description = "Upload the anomaly model here: ml/train_anomaly.py --upload s3://<this>/models/anomaly/model.tar.gz"
  value       = aws_s3_bucket.artifacts.id
}

output "db_endpoint" {
  value = aws_db_instance.main.address
}

output "api_instance_id" {
  description = "Connect with: aws ssm start-session --target <id>"
  value       = aws_instance.api.id
}

output "anomaly_endpoint" {
  value = var.enable_anomaly_endpoint ? aws_sagemaker_endpoint.anomaly[0].name : "(disabled)"
}
