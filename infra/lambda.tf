resource "aws_lambda_function" "ingestion" {
  function_name    = "${local.name}-ingestion"
  role             = aws_iam_role.ingestion.arn
  runtime          = "python3.12"
  handler          = "handler.lambda_handler"
  filename         = var.lambda_zip_path
  source_code_hash = filebase64sha256(var.lambda_zip_path)
  timeout          = 300
  memory_size      = 1024

  vpc_config {
    subnet_ids         = local.subnet_ids
    security_group_ids = [aws_security_group.lambda.id]
  }

  environment {
    variables = {
      DB_HOST                    = aws_db_instance.main.address
      DB_NAME                    = "ledgerlens"
      DB_USER                    = "ledgerlens"
      DB_PASSWORD                = var.db_password # demo; use Secrets Manager in production
      BEDROCK_EMBEDDING_MODEL_ID = var.bedrock_embedding_model_id
    }
  }
}

resource "aws_cloudwatch_log_group" "ingestion" {
  name              = "/aws/lambda/${aws_lambda_function.ingestion.function_name}"
  retention_in_days = 14
}

resource "aws_lambda_permission" "s3" {
  statement_id  = "AllowS3Invoke"
  action        = "lambda:InvokeFunction"
  function_name = aws_lambda_function.ingestion.function_name
  principal     = "s3.amazonaws.com"
  source_arn    = aws_s3_bucket.policy_docs.arn
}

resource "aws_s3_bucket_notification" "policy_upload" {
  bucket = aws_s3_bucket.policy_docs.id

  lambda_function {
    lambda_function_arn = aws_lambda_function.ingestion.arn
    events              = ["s3:ObjectCreated:*"]
    filter_prefix       = "policies/"
    filter_suffix       = ".pdf"
  }

  depends_on = [aws_lambda_permission.s3]
}
