#!/usr/bin/env bash
set -euo pipefail
release_dir=$(cd -- "$(dirname -- "$0")/../.." && pwd)
version=${1:?传入已构建镜像的发布版本}
[[ "$version" =~ ^[a-zA-Z0-9][a-zA-Z0-9.-]{0,63}$ ]] || exit 1
docker image inspect "rag-backend:$version" >/dev/null
exec 9>/run/lock/rag-news-install.lock
flock -n 9 || { echo '另一个资讯安装正在运行。' >&2; exit 1; }
timer_active=false
if systemctl is-active --quiet rag-news.timer; then
  timer_active=true
  systemctl stop rag-news.timer
fi
case "$(systemctl show rag-news.service -p ActiveState --value 2>/dev/null)" in
  active|activating|deactivating)
    $timer_active && systemctl start rag-news.timer
    echo '资讯任务正在执行，请完成后再升级。' >&2
    exit 1 ;;
esac
trap '$timer_active && systemctl start rag-news.timer || true' EXIT
env_file=/etc/rag/news.env
umask 077
install -d -m 700 /etc/rag
if [[ ! -f "$env_file" ]]; then
  if [[ -d /srv/rag/mysql && -n "$(ls -A /srv/rag/mysql)" ]]; then
    echo '已有数据库；请先配置匹配凭据的 /etc/rag/news.env，禁止重新生成密码。' >&2
    exit 1
  fi
  {
    printf 'RAG_RELEASE=%s\nRAG_DATA_DIR=/srv/rag\n' "$version"
    printf 'MYSQL_ROOT_PASSWORD=%s\n' "$(openssl rand -hex 32)"
    printf 'DB_PASSWORD=%s\n' "$(openssl rand -hex 32)"
    printf 'NEWS_DB_PASSWORD=%s\n' "$(openssl rand -hex 32)"
  } > "$env_file"
fi
chmod 600 "$env_file"
news_password=$(sed -n 's/^NEWS_DB_PASSWORD=//p' "$env_file")
[[ "$news_password" =~ ^[a-f0-9]{64}$ ]] || { echo 'NEWS_DB_PASSWORD 必须为64位随机十六进制字符串。' >&2; exit 1; }
sed -i "s/^RAG_RELEASE=.*/RAG_RELEASE=$version/" "$env_file"
cd "$release_dir"
docker compose --env-file "$env_file" -f deploy/server/compose.news.yaml config --quiet
docker compose --env-file "$env_file" -f deploy/server/compose.news.yaml up -d --no-build --pull never --wait --wait-timeout 180 mysql
printf "CREATE USER IF NOT EXISTS 'rag_news'@'%%' IDENTIFIED BY '%s'; ALTER USER 'rag_news'@'%%' IDENTIFIED BY '%s'; GRANT SELECT, INSERT, UPDATE ON learn_platform.knowledge_news TO 'rag_news'@'%%';\n" "$news_password" "$news_password" |
  docker compose --env-file "$env_file" -f deploy/server/compose.news.yaml exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot'
install -d /opt/rag
if [[ -e /opt/rag/news-current && ! -L /opt/rag/news-current ]]; then
  echo '/opt/rag/news-current 必须为发布版本软链接，拒绝覆盖目录。' >&2
  exit 1
fi
ln -sfn "$release_dir" /opt/rag/news-current
install -m 644 deploy/server/rag-news.service deploy/server/rag-news.timer /etc/systemd/system/
systemctl daemon-reload
systemctl enable --now rag-news.timer
systemctl start rag-news.service
systemctl list-timers rag-news.timer --no-pager
