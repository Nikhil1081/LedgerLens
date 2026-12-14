resource "aws_db_subnet_group" "main" {
  name       = "${local.name}-db"
  subnet_ids = local.subnet_ids
}

# PostgreSQL 16 on RDS supports the pgvector extension; the backend's Flyway migration runs CREATE EXTENSION vector.
resource "aws_db_instance" "main" {
  identifier              = "${local.name}-db"
  engine                  = "postgres"
  engine_version          = "16"
  instance_class          = var.db_instance_class
  allocated_storage       = 20
  storage_type            = "gp3"
  storage_encrypted       = true
  db_name                 = "ledgerlens"
  username                = "ledgerlens"
  password                = var.db_password
  db_subnet_group_name    = aws_db_subnet_group.main.name
  vpc_security_group_ids  = [aws_security_group.db.id]
  publicly_accessible     = false
  backup_retention_period = 1
  skip_final_snapshot     = true # demo stack
  deletion_protection     = false
  apply_immediately       = true
}
