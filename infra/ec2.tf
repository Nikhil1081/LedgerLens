data "aws_ssm_parameter" "al2023" {
  name = "/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-x86_64"
}

resource "aws_instance" "api" {
  ami                    = data.aws_ssm_parameter.al2023.value
  instance_type          = var.ec2_instance_type
  subnet_id              = local.subnet_ids[0]
  vpc_security_group_ids = [aws_security_group.api.id]
  iam_instance_profile   = aws_iam_instance_profile.api.name

  metadata_options {
    http_tokens = "required" # IMDSv2 only
  }

  root_block_device {
    volume_size = 16
    encrypted   = true
  }

  user_data_replace_on_change = true
  user_data = templatefile("${path.module}/user_data.sh.tftpl", {
    jar_s3_uri       = "s3://${aws_s3_bucket.artifacts.id}/${aws_s3_object.app_jar.key}"
    jar_etag         = aws_s3_object.app_jar.etag
    region           = var.aws_region
    db_url           = "jdbc:postgresql://${aws_db_instance.main.address}:5432/ledgerlens?sslmode=require"
    db_password      = var.db_password
    jwt_secret       = var.jwt_secret
    admin_password   = var.admin_password
    policy_bucket    = aws_s3_bucket.policy_docs.id
    bedrock_model_id = var.bedrock_model_id
    embedding_model  = var.bedrock_embedding_model_id
    anomaly_endpoint = "${local.name}-anomaly"
  })

  tags = {
    Name = "${local.name}-api"
  }

  depends_on = [aws_db_instance.main]
}
