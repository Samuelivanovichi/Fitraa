#!/usr/bin/env bash
# ==============================================================================
# FITRAA — Endereço HTTPS fixo e gratuito via Tailscale Funnel (sem domínio)
#
# Publica http://localhost:3000 em https://<maquina>.<tailnet>.ts.net
# A configuração fica salva e volta sozinha quando o PC reinicia.
#
# Uso:
#   ./scripts/setup-tailscale-funnel.sh
# ==============================================================================
set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

if ! command -v tailscale >/dev/null 2>&1; then
  echo "ERRO: tailscale não encontrado. Instale com: sudo snap install tailscale"
  exit 1
fi

echo "[1/4] Ativando Funnel (HTTPS público) para a porta 3000..."
if ! OUTPUT="$(timeout 30 tailscale funnel --bg 3000 2>&1)"; then
  echo "${OUTPUT}"
  if echo "${OUTPUT}" | grep -qi "access denied\|permission\|operator"; then
    echo ""
    echo "Rode uma única vez e depois execute este script de novo:"
    echo "  sudo tailscale set --operator=\$USER"
  elif echo "${OUTPUT}" | grep -qi "not enabled"; then
    echo ""
    echo "Abra o link acima, clique em 'Enable Funnel' e execute este script de novo."
  fi
  exit 1
fi
echo "${OUTPUT}"

echo "[2/4] Descobrindo o endereço HTTPS fixo..."
DNS_NAME="$(tailscale status --json | python3 -c "import sys,json; print((json.load(sys.stdin).get('Self') or {}).get('DNSName','').rstrip('.'))")"
if [ -z "${DNS_NAME}" ]; then
  echo "ERRO: não foi possível obter o nome DNS da máquina no Tailscale."
  exit 1
fi
PUBLIC_URL="https://${DNS_NAME}"
echo "      ${PUBLIC_URL}"

echo "[3/4] Atualizando .env e reiniciando o back-end..."
python3 - "${PROJECT_ROOT}/.env" "${PUBLIC_URL}" <<'PY'
import sys, pathlib, os
env_path = pathlib.Path(sys.argv[1])
pub_url = sys.argv[2]
lines = env_path.read_text(encoding="utf-8").splitlines()
out, has_front, has_cors = [], False, False
for line in lines:
    s = line.strip()
    if s.startswith("FITRAA_FRONTEND_URL="):
        out.append(f"FITRAA_FRONTEND_URL={pub_url}")
        has_front = True
    elif s.startswith("CORS_ALLOWED_ORIGINS="):
        origins = [o.strip() for o in s.split("=", 1)[1].split(",") if o.strip()]
        if pub_url not in origins:
            origins.append(pub_url)
        out.append("CORS_ALLOWED_ORIGINS=" + ",".join(origins))
        has_cors = True
    else:
        out.append(line)
if not has_front:
    out.append(f"FITRAA_FRONTEND_URL={pub_url}")
if not has_cors:
    out.append(f"CORS_ALLOWED_ORIGINS=http://localhost:3000,{pub_url}")
env_path.write_text("\n".join(out) + "\n", encoding="utf-8")
os.chmod(env_path, 0o600)
PY

cd "${PROJECT_ROOT}"
docker-compose rm -sf backend >/dev/null
docker-compose up -d backend

echo "      Aguardando o back-end ficar saudável..."
for i in $(seq 1 40); do
  if curl -fsS "http://localhost:3000/api/v1/health" >/dev/null 2>&1; then
    break
  fi
  sleep 2
done

echo "[4/4] Testando o endereço público..."
if curl -fsS --max-time 20 "${PUBLIC_URL}/api/v1/health" >/dev/null 2>&1; then
  echo "      OK: ${PUBLIC_URL} está no ar com HTTPS."
else
  echo "      Aviso: o certificado HTTPS pode levar 1-2 minutos na primeira vez."
  echo "      Teste depois no navegador: ${PUBLIC_URL}"
fi

echo ""
echo "======================================================================"
echo " ENDEREÇO FIXO DO FITRAA: ${PUBLIC_URL}"
echo ""
echo " Gere o APK em https://www.pwabuilder.com colando esse endereço."
echo "======================================================================"
