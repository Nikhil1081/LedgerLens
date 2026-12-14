#!/usr/bin/env bash
# Builds ingestion/dist/ingestion.zip for the Lambda python3.12 x86_64 runtime (boto3 is provided by the runtime).
set -euo pipefail
cd "$(dirname "$0")"
rm -rf dist/build && mkdir -p dist/build
pip install --quiet --target dist/build --platform manylinux2014_x86_64 --implementation cp \
  --python-version 3.12 --only-binary=:all: -r requirements.txt
cp -r handler.py ledgerlens_ingest dist/build/
(cd dist/build && zip -qr ../ingestion.zip . -x '*__pycache__*')
echo "Built $(pwd)/dist/ingestion.zip"
