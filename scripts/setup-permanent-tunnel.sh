#!/usr/bin/env bash
# ==============================================================================
# FITRAA — Configurador Automático de Cloudflare Named Tunnel Permanente
#
# Configura um domínio HTTPS fixo (nunca muda!) apontando para o FITRAA,
# ativa serviço em segundo plano (systemd --user) e atualiza o .env/backend.
#
# Pré-requisito:
#   Ter uma conta gratuita na Cloudflare com um domínio adicionado no DNS dela.
#
# Uso:
#   ./scripts/setup-permanent-tunnel.sh app.seudominio.com
# ==============================================================================
set -euo pipefail

DOMAIN="${1:-}"
if [ -z "$DOMAIN" ]; then
  echo "Uso: $0 <SUBDOMINIO_OU_DOMINIO>"
  echo "Exemplo: $0 app.fitraa.com.br"
  exit 1
fi

# Remove https:// ou barras se o usuário colou URL inteira
DOMAIN="${DOMAIN#https://}"
DOMAIN="${DOMAIN#http://}"
DOMAIN="${DOMAIN%%/*}"

CLOUDFLARED="${HOME}/.local/bin/cloudflared"
if [ ! -x "$CLOUDFLARED" ]; then
  CLOUDFLARED="$(command -v cloudflared || true)"
fi
if [ -z "$CLOUDFLARED" ]; then
  echo "ERRO: cloudflared não encontrado."
  exit 1
fi

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TUNNEL_NAME="fitraa"
CF_DIR="${HOME}/.cloudflared"
mkdir -p "${CF_DIR}"

echo "======================================================================"
echo " FITRAA — Cloudflare Named Tunnel Permanente"
echo " Domínio HTTPS fixo: https://${DOMAIN}"
echo "======================================================================"

if [ ! -f "${CF_DIR}/cert.pem" ]; then
  echo "[1/5] Abrindo login da Cloudflare (autorize o domínio '${DOMAIN}' no navegador)..."
  "${CLOUDFLARED}" tunnel login
else
  echo "[1/5] Certificado Cloudflare já encontrado em ${CF_DIR}/cert.pem."
fi

echo "[2/5] Criando (ou reutilizando) o túnel permanente '${TUNNEL_NAME}'..."
TUNNEL_ID="$("${CLOUDFLARED}" tunnel list -o json | python3 -c "
import sys, json
data = json.load(sys.stdin) or []
for t in data:
    if t.get('name') == '${TUNNEL_NAME}' and not t.get('deleted_at'):
        print(t['id'])
        break
")"

if [ -z "${TUNNEL_ID}" ]; then
  "${CLOUDFLARED}" tunnel create "${TUNNEL_NAME}"
  TUNNEL_ID="$("${CLOUDFLARED}" tunnel list -o json | python3 -c "
import sys, json
data = json.load(sys.stdin) or []
for t in data:
    if t.get('name') == '${TUNNEL_NAME}' and not t.get('deleted_at'):
        print(t['id'])
        break
")"
fi

if [ -z "${TUNNEL_ID}" ]; then
  echo "ERRO: Não foi possível obter o ID do túnel '${TUNNEL_NAME}'."
  exit 1
fi
echo "      Tunnel ID: ${TUNNEL_ID}"

echo "[3/5] Criando rota DNS automática para https://${DOMAIN}..."
"${CLOUDFLARED}" tunnel route dns --overwrite-dns "${TUNNEL_NAME}" "${DOMAIN}"

CRED_FILE="${CF_DIR}/${TUNNEL_ID}.json"
CONFIG_FILE="${CF_DIR}/config.yml"
cat > "${CONFIG_FILE}" <<EOF
tunnel: ${TUNNEL_ID}
credentials-file: ${CRED_FILE}

ingress:
  - hostname: ${DOMAIN}
    service: http://localhost:3000
    originRequest:
      noTLSVerify: false
  - service: http_status:404
EOF
chmod 600 "${CONFIG_FILE}"
echo "      Configuração salva em ${CONFIG_FILE}"

echo "[4/5] Atualizando .env com https://${DOMAIN} e reiniciando o back-end..."
python3 - "${PROJECT_ROOT}/.env" "https://${DOMAIN}" <<'PY'
import sys, pathlib, os
env_path = pathlib.Path(sys.argv[1])
pub_url = sys.argv[2]
lines = env_path.read_text(encoding="utf-8").splitlines()
out = []
for line in lines:
    s = line.strip()
    if s.startswith("FITRAA_FRONTEND_URL="):
        out.append(f"FITRAA_FRONTEND_URL={pub_url}")
    elif s.startswith("CORS_ALLOWED_ORIGINS="):
        origins = [o.strip() for o in s.split("=", 1)[1].split(",") if o.strip()]
        if pub_url not in origins:
            origins.append(pub_url)
        out.append("CORS_ALLOWED_ORIGINS=" + ",".join(origins))
    else:
        out.append(line)
env_path.write_text("\n".join(out) + "\n", encoding="utf-8")
os.chmod(env_path, 0o600)
PY

cd "${PROJECT_ROOT}"
docker-compose rm -sf backend && docker-compose up -d backend

echo "[5/5] Ativando túnel em segundo plano automático (systemd --user)..."
SYSTEMD_DIR="${HOME}/.config/systemd/user"
mkdir -p "${SYSTEMD_DIR}"
cat > "${SYSTEMD_DIR}/fitraa-tunnel.service" <<EOF
[Unit]
Description=FITRAA Permanent Cloudflare Tunnel
After=network-online.target
Wants=network-online.target

[Service]
Type=simple
ExecStart=${CLOUDFLARED} tunnel --config ${CONFIG_FILE} run ${TUNNEL_NAME}
Restart=always
RestartSec=5

[Install]
WantedBy=default.target
EOF

systemctl --user daemon-reload
systemctl --user enable --now fitraa-tunnel.service

echo ""
echo "======================================================================"
echo " TÚNEL PERMANENTE ATIVO!"
echo " URL fixa do seu FITRAA: https://${DOMAIN}"
echo ""
echo " Agora gere seu APK permanente em:"
echo "   1) https://www.pwabuilder.com  (cole https://${DOMAIN})"
echo "   OU"
echo "   2) ./scripts/build-apk.sh https://${DOMAIN}"
echo "======================================================================"
