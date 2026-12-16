#!/usr/bin/env bash
set -euo pipefail

PROJECT_ID="${GCP_PROJECT_ID:?Set GCP_PROJECT_ID first}"
REGION="${GCP_REGION:-asia-south1}"
SERVICE_NAME="astra-backend"
BUCKET_NAME="${PROJECT_ID}-astra-artifacts"

gcloud config set project "$PROJECT_ID"

# 1. Enable required Google Cloud APIs
gcloud services enable \
  run.googleapis.com \
  firestore.googleapis.com \
  secretmanager.googleapis.com \
  cloudtasks.googleapis.com \
  storage.googleapis.com \
  cloudbuild.googleapis.com

# 2. Create private GCS bucket for user attachments & encrypted task screenshots
gsutil mb -l "$REGION" "gs://${BUCKET_NAME}" || true
gsutil uniformbucketlevelaccess set on "gs://${BUCKET_NAME}"

# 3. Create Cloud Tasks durable queue
gcloud tasks queues create astra-task-queue --location="$REGION" || true

# 4. Create Secrets (populate values once in Secret Manager console or CLI)
gcloud secrets create GEMINI_API_KEY --replication-policy="automatic" || true
gcloud secrets create OTP_ENCRYPTION_KEY --replication-policy="automatic" || true

# 5. Build & Deploy container to Cloud Run (2 vCPU, 2Gi RAM required for Playwright Chromium)
gcloud run deploy "$SERVICE_NAME" \
  --source ../backend \
  --region "$REGION" \
  --platform managed \
  --allow-unauthenticated \
  --memory 2Gi \
  --cpu 2 \
  --timeout 600 \
  --min-instances 0 \
  --max-instances 10 \
  --set-env-vars "ENVIRONMENT=production,GCP_PROJECT_ID=${PROJECT_ID},GCP_REGION=${REGION},GCS_BUCKET_NAME=${BUCKET_NAME}"
