#!/bin/sh
(
set -eu
# setup.ps1 genera una contraseña hexadecimal, sin caracteres SQL especiales.
case "$KC_DB_PASSWORD" in ''|*[!a-fA-F0-9]*) echo 'KC_DB_PASSWORD debe ser hexadecimal' >&2; exit 1;; esac
mariadb -uroot -p"$MARIADB_ROOT_PASSWORD" <<SQL
CREATE DATABASE IF NOT EXISTS keycloak CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'keycloak_user'@'%' IDENTIFIED BY '$KC_DB_PASSWORD';
GRANT ALL PRIVILEGES ON keycloak.* TO 'keycloak_user'@'%';
SQL

)
