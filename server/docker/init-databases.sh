#!/bin/sh
set -eu
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB"     -v home_password="$HOME_DB_PASSWORD" -v cleaning_password="$CLEANING_DB_PASSWORD" -v history_password="$HISTORY_DB_PASSWORD" <<'SQL'
CREATE ROLE home_app LOGIN PASSWORD :'home_password';
CREATE ROLE cleaning_app LOGIN PASSWORD :'cleaning_password';
CREATE ROLE history_app LOGIN PASSWORD :'history_password';
CREATE DATABASE home OWNER home_app;
CREATE DATABASE cleaning OWNER cleaning_app;
CREATE DATABASE history OWNER history_app;
SQL
