resource "aws_s3_bucket" "policy_docs" {
  bucket_prefix = "${local.name}-policy-docs-"
  force_destroy = true # demo stack: allow `terraform destroy` to empty it
}

resource "aws_s3_bucket" "artifacts" {
  bucket_prefix = "${local.name}-artifacts-"
  force_destroy = true
}

resource "aws_s3_bucket_public_access_block" "policy_docs" {
  bucket                  = aws_s3_bucket.policy_docs.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_public_access_block" "artifacts" {
  bucket                  = aws_s3_bucket.artifacts.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_server_side_encryption_configuration" "policy_docs" {
  bucket = aws_s3_bucket.policy_docs.id
  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_server_side_encryption_configuration" "artifacts" {
  bucket = aws_s3_bucket.artifacts.id
  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_versioning" "policy_docs" {
  bucket = aws_s3_bucket.policy_docs.id
  versioning_configuration {
    status = "Enabled"
  }
}

# The API jar is shipped through S3; the instance downloads it at boot.
resource "aws_s3_object" "app_jar" {
  bucket = aws_s3_bucket.artifacts.id
  key    = "app/ledgerlens.jar"
  source = var.app_jar_path
  etag   = filemd5(var.app_jar_path)
}
