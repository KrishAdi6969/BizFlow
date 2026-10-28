#!/usr/bin/env bash
set -euo pipefail

TARGET_ENV="${1:-}"
if [ -z "$TARGET_ENV" ]; then
  read -r -p "Select target environment (dev / prod / both) [dev]: " input_env
  TARGET_ENV="${input_env:-dev}"
fi

case "$TARGET_ENV" in
  dev|prod|both) ;;
  *)
    echo "Error: Invalid environment '$TARGET_ENV'. Choose 'dev', 'prod', or 'both'." >&2
    exit 1
    ;;
esac

VM_HOST="${VM_HOST:-csci5308-vm5.research.cs.dal.ca}"
VM_DEPLOY_DIR="${VM_DEPLOY_DIR:-bizflow}"
DEFAULT_KEY="$HOME/.ssh/vm5_deploy_key"

if [ -z "${VM_USER:-}" ]; then
  read -r -p "Enter VM SSH username [student]: " input_user
  VM_USER="${input_user:-student}"
fi

CONTROL_SOCKET="/tmp/bizflow-ssh-$$.sock"
cleanup() {
  ssh -S "$CONTROL_SOCKET" -O exit "$VM_USER@$VM_HOST" 2>/dev/null || true
  rm -f "$CONTROL_SOCKET"
}
trap cleanup EXIT

SSH_OPTS=(
  -o "ControlMaster=auto"
  -o "ControlPath=$CONTROL_SOCKET"
  -o "ControlPersist=5m"
)

if [ -f "$DEFAULT_KEY" ] && ssh -i "$DEFAULT_KEY" -o BatchMode=yes -o ConnectTimeout=5 "$VM_USER@$VM_HOST" "true" 2>/dev/null; then
  SSH_OPTS+=(-i "$DEFAULT_KEY" -o "PreferredAuthentications=publickey")
elif ssh -o BatchMode=yes -o ConnectTimeout=5 "$VM_USER@$VM_HOST" "true" 2>/dev/null; then
  :
else
  echo "---------------------------------------------------------------------"
  echo "No passwordless SSH key detected for $VM_USER@$VM_HOST."
  echo "To avoid entering your password on future deployments, run:"
  echo "  ssh-keygen -t ed25519 -f ~/.ssh/vm5_deploy_key -N \"\""
  echo "  ssh-copy-id -i ~/.ssh/vm5_deploy_key.pub $VM_USER@$VM_HOST"
  echo "---------------------------------------------------------------------"
  echo "Continuing with interactive password authentication..."
fi

./backend/mvnw -f backend/pom.xml clean package -DskipTests -B
BUILT_JAR=$(ls backend/target/*.jar | head -n 1)

ssh "${SSH_OPTS[@]}" "$VM_USER@$VM_HOST" "mkdir -p $VM_DEPLOY_DIR/backend/target"
scp "${SSH_OPTS[@]}" docker-compose.yml "$VM_USER@$VM_HOST:$VM_DEPLOY_DIR/docker-compose.yml"
scp "${SSH_OPTS[@]}" backend/Dockerfile backend/.dockerignore "$VM_USER@$VM_HOST:$VM_DEPLOY_DIR/backend/"

if [ "$TARGET_ENV" = "dev" ] || [ "$TARGET_ENV" = "both" ]; then
  scp "${SSH_OPTS[@]}" "$BUILT_JAR" "$VM_USER@$VM_HOST:$VM_DEPLOY_DIR/backend/target/bizflow-dev.jar"
fi

if [ "$TARGET_ENV" = "prod" ] || [ "$TARGET_ENV" = "both" ]; then
  scp "${SSH_OPTS[@]}" "$BUILT_JAR" "$VM_USER@$VM_HOST:$VM_DEPLOY_DIR/backend/target/bizflow-prod.jar"
fi

if [ "$TARGET_ENV" = "dev" ]; then
  ssh "${SSH_OPTS[@]}" "$VM_USER@$VM_HOST" "cd $VM_DEPLOY_DIR && (docker compose up -d --build bizflow-dev || docker-compose up -d --build bizflow-dev)"
elif [ "$TARGET_ENV" = "prod" ]; then
  ssh "${SSH_OPTS[@]}" "$VM_USER@$VM_HOST" "cd $VM_DEPLOY_DIR && (docker compose up -d --build bizflow-prod || docker-compose up -d --build bizflow-prod)"
else
  ssh "${SSH_OPTS[@]}" "$VM_USER@$VM_HOST" "cd $VM_DEPLOY_DIR && (docker compose up -d --build || docker-compose up -d --build)"
fi
