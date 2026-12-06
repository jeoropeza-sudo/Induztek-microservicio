#!/bin/sh
set -eu

for database in \
  induztek_auth \
  induztek_usuarios \
  induztek_empresas \
  induztek_equipos \
  induztek_instrumentos \
  induztek_protocolos
do
  mysql --protocol=socket -uroot -p"${MYSQL_ROOT_PASSWORD}" <<SQL
CREATE DATABASE IF NOT EXISTS \`${database}\`;
CREATE USER IF NOT EXISTS '${MYSQL_APP_USER}'@'%' IDENTIFIED BY '${MYSQL_APP_PASSWORD}';
GRANT ALL PRIVILEGES ON \`${database}\`.* TO '${MYSQL_APP_USER}'@'%';
SQL
done
