#!/usr/bin/env bash
# 把仓库推到 GitHub 并触发 Actions 出包。
#
#   ./scripts/publish.sh https://github.com/<user>/<repo>.git          # 已登录（凭据管理器 / SSH）
#   ./scripts/publish.sh https://github.com/<user>/<repo>.git <PAT>    # 用一次性 token 推
#
# 用 token 推送时，推完会把 remote 改回不含 token 的地址；
# 但 .git/config 会短暂写入过 token，建议用完立刻去 GitHub 撤销这个 token。
set -euo pipefail
cd "$(dirname "$0")/.."

repo="${1:?用法: publish.sh <仓库地址> [PAT]}"
token="${2:-}"
branch="$(git rev-parse --abbrev-ref HEAD)"

git remote remove origin 2>/dev/null || true
if [[ -n "$token" ]]; then
  push_url="https://x-access-token:${token}@${repo#https://}"
  git remote add origin "$push_url"
  git push -u origin "$branch:main"
  git remote set-url origin "$repo"
else
  git remote add origin "$repo"
  git push -u origin "$branch:main"
fi

echo
echo "已推送 $(git rev-parse --short HEAD) → $repo"
echo "看构建进度： ${repo%.git}/actions"
echo "产物：Actions → android → 最近一次运行 → Artifacts → JumpAssist-apk"
