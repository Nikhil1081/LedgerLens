# Isolation Forest endpoint. Off by default because real-time endpoints bill per hour:
#   terraform apply -var enable_anomaly_endpoint=true    # before a demo
#   terraform apply -var enable_anomaly_endpoint=false   # right after
data "aws_sagemaker_prebuilt_ecr_image" "sklearn" {
  count           = var.enable_anomaly_endpoint ? 1 : 0
  repository_name = "sagemaker-scikit-learn"
  image_tag       = var.sklearn_image_tag
}

locals {
  anomaly_model_uri = "s3://${aws_s3_bucket.artifacts.id}/${var.anomaly_model_s3_key}"
}

resource "aws_sagemaker_model" "anomaly" {
  count              = var.enable_anomaly_endpoint ? 1 : 0
  name               = "${local.name}-anomaly"
  execution_role_arn = aws_iam_role.sagemaker.arn

  primary_container {
    image          = data.aws_sagemaker_prebuilt_ecr_image.sklearn[0].registry_path
    model_data_url = local.anomaly_model_uri
    environment = {
      SAGEMAKER_PROGRAM          = "inference.py"
      SAGEMAKER_SUBMIT_DIRECTORY = local.anomaly_model_uri # serving code is packaged inside model.tar.gz
      SAGEMAKER_REGION           = var.aws_region
    }
  }
}

resource "aws_sagemaker_endpoint_configuration" "anomaly" {
  count = var.enable_anomaly_endpoint ? 1 : 0
  name  = "${local.name}-anomaly-${substr(sha1(local.anomaly_model_uri), 0, 8)}"

  production_variants {
    variant_name           = "primary"
    model_name             = aws_sagemaker_model.anomaly[0].name
    initial_instance_count = 1
    instance_type          = var.sagemaker_instance_type
  }

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_sagemaker_endpoint" "anomaly" {
  count                = var.enable_anomaly_endpoint ? 1 : 0
  name                 = "${local.name}-anomaly"
  endpoint_config_name = aws_sagemaker_endpoint_configuration.anomaly[0].name
}
