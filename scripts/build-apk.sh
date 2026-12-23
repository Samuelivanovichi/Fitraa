#!/usr/bin/env bash
# ==============================================================================
# FITRAA — Android APK Builder (Trusted Web Activity via Google Bubblewrap)
#
# Gera um arquivo app-release-signed.apk nativo em tela cheia (sem barra do
# navegador) pronto para instalar no seu celular e enviar para amigos.
#
# Uso:
#   chmod +x scripts/build-apk.sh
#   ./scripts/build-apk.sh https://seu-dominio-https-fitraa.com
# ==============================================================================
set -euo pipefail

PUBLIC_URL="${1:-}"
if [ -z "$PUBLIC_URL" ]; then
  echo "Uso: $0 <URL_HTTPS_PUBLICA_DO_FITRAA>"
  echo "Exemplo: $0 https://fitraa.seudominio.com"
  exit 1
fi

# Strip trailing slash
PUBLIC_URL="${PUBLIC_URL%/}"
if [[ ! "$PUBLIC_URL" =~ ^https:// ]]; then
  echo "ERRO: A URL precisa começar com https:// (exigência do Android TWA e cookies HTTPS)."
  exit 1
fi

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TWA_DIR="${PROJECT_ROOT}/android-twa"
MANIFEST_URL="${PUBLIC_URL}/manifest.webmanifest"

echo "======================================================================"
echo " FITRAA Android APK Builder"
echo " Manifesto: ${MANIFEST_URL}"
echo " Pasta TWA: ${TWA_DIR}"
echo "======================================================================"

echo "[1/4] Verificando manifesto PWA em ${MANIFEST_URL}..."
curl -fsS "${MANIFEST_URL}" >/dev/null || {
  echo "ERRO: Não foi possível acessar ${MANIFEST_URL}. Verifique se o servidor HTTPS está no ar."
  exit 1
}

mkdir -p "${TWA_DIR}"
cd "${TWA_DIR}"

if [ ! -f "twa-manifest.json" ]; then
  echo "[2/4] Inicializando projeto Android TWA com Bubblewrap..."
  echo "      (Na 1ª execução o Bubblewrap baixa JDK/Android Build Tools automaticamente se necessário)"
  npx --yes @bubblewrap/cli init --manifest="${MANIFEST_URL}"
else
  echo "[2/4] Atualizando projeto Android TWA existente..."
  npx --yes @bubblewrap/cli update
fi

echo "[3/4] Compilando e assinando o APK Android..."
npx --yes @bubblewrap/cli build

echo "[4/4] Extraindo SHA-256 para remover a barra do navegador (Digital Asset Links)..."
if [ -f "android.keystore" ]; then
  echo "Dica: Rode o comando abaixo para obter sua impressão digital SHA-256 e cole em:"
  echo "  frontend/public/.well-known/assetlinks.json"
  echo ""
  echo "  keytool -list -v -keystore ${TWA_DIR}/android.keystore | grep SHA256"
  echo ""
fi

APK_PATH="${TWA_DIR}/app-release-signed.apk"
if [ -f "${APK_PATH}" ]; then
  cp "${APK_PATH}" "${PROJECT_ROOT}/FITRAA-android.apk"
  echo "======================================================================"
  echo " SUCESSO! APK pronto para enviar para seus amigos:"
  echo "   ${PROJECT_ROOT}/FITRAA-android.apk"
  echo "======================================================================"
else
  echo "Build finalizado. Verifique os arquivos .apk dentro de ${TWA_DIR}/"
fi
