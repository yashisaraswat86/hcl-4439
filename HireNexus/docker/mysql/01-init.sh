#!/bin/sh
set -eu
# This runs only on initialization of an empty database volume.
case "$NOTIFICATION_DB_PASSWORD" in
  ''|*[!a-fA-F0-9]*) echo 'Notification password must be generated hex' >&2; exit 1;;
esac
[ "${#NOTIFICATION_DB_PASSWORD}" -ge 48 ] || exit 1
MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -u root <<SQL
CREATE DATABASE IF NOT EXISTS notification_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS 'notification'@'%' IDENTIFIED BY '${NOTIFICATION_DB_PASSWORD}';
GRANT ALL PRIVILEGES ON notification_db.* TO 'notification'@'%';
SQL
