# Инфраструктура проекта

> [!NOTE]
> Вся инфраструктура проекта была развернута локально для повышения конкурентоспособности по сравнению с решениями других команд, а также самопрезентации возможностей и мультикомпетентности команды.
>
> _Документ подготовил [Александр Подстречный](https://vk.ru/tankalxat34)_

## Аппаратные-программные средства

Проект развернут на следующих виртуальных машинах под управлением операционной системы РЕД ОС 8.0:

- `2mph-etcd01n1`, `2mph-etcd01n2`, `2mph-etcd01n3` (на каждой CPU 2, RAM 2GB)- отказоустойчивый трехузловой кластер etcd версии 3.7.0;
- `2mph-pg01n1`, `2mph-pg01n2` (на каждой CPU 4, RAM 6 GB)- отказоустойчивый двухузловой кластер PostgreSQL 18.6 под управлением Patroni;
- `2mph-app` (CPU 2, RAM 4) - виртуальная машина с развернутым приложением внутри Docker.

Использован PostgreSQL версии 18.6, развернутый в отказоустойчивой конфигурации под управлением Patroni.

Все виртуальные машины находятся в одной подсети в домене DNS-зоне ola.local. Сервер приложения также имеет IP адрес в зоне mephi.local, чтобы можно было осуществлять доступ к приложению по адресу [http://app.mephi.local:8080](http://app.mephi.local:8080).

### Аппаратные особенности виртуальных машин под СУБД

На серверах СУБД используется дисковая разметка:

```bash
Файловая система             Размер Использовано  Дост Использовано% Cмонтировано в
/dev/mapper/vg_data-data       4,9G          33M  4,6G            1% /data      # данные кластера баз данных
/dev/mapper/vg_wal-wal         2,0G         353M  1,5G           19% /wal       # журналы предзаписи
/dev/mapper/vg_log-log         986M         680K  918M            1% /log       # хранение логов СУБД
/dev/mapper/vg_backup-backup   9,8G          24K  9,3G            1% /backup    # хранение резервных копий СУБД
```

## etcd

В качестве хранилища состояния кластера Patroni развернут отказоустойчивый трехузловой кластер etcd версии 3.7.0 на трех виртуальных машинах. Узлы кластера одноименны виртальной машине:

```bash
[avpodstrechnyy@2mph-etcd01n1 ~]$ etcdctl endpoint status --cluster  -w table
┌───────────────────────────┬──────────────────┬─────────┬─────────────────┬─────────┬────────┬───────────────────────┬────────┬───────────┬────────────┬───────────┬────────────┬────────────────────┬────────┬──────────────────────────┬───────────────────┐
│         ENDPOINT          │        ID        │ VERSION │ STORAGE VERSION │ DB SIZE │ IN USE │ PERCENTAGE NOT IN USE │ QUOTA  │ IS LEADER │ IS LEARNER │ RAFT TERM │ RAFT INDEX │ RAFT APPLIED INDEX │ ERRORS │ DOWNGRADE TARGET VERSION │ DOWNGRADE ENABLED │
├───────────────────────────┼──────────────────┼─────────┼─────────────────┼─────────┼────────┼───────────────────────┼────────┼───────────┼────────────┼───────────┼────────────┼────────────────────┼────────┼──────────────────────────┼───────────────────┤
│ http://2mph-etcd01n2:2379 │  77ef5e2864bc2c4 │   3.7.0 │           3.7.0 │   61 kB │  41 kB │                   34% │ 6.4 GB │     false │      false │         6 │        674 │                674 │        │                          │             false │
│ http://2mph-etcd01n1:2379 │ 5d7a5486730f299e │   3.7.0 │           3.7.0 │   66 kB │  41 kB │                   38% │ 6.4 GB │      true │      false │         6 │        674 │                674 │        │                          │             false │
│ http://2mph-etcd01n3:2379 │ da4048db172f4b99 │   3.7.0 │           3.7.0 │   61 kB │  41 kB │                   34% │ 6.4 GB │     false │      false │         6 │        674 │                674 │        │                          │             false │
└───────────────────────────┴──────────────────┴─────────┴─────────────────┴─────────┴────────┴───────────────────────┴────────┴───────────┴────────────┴───────────┴────────────┴────────────────────┴────────┴──────────────────────────┴───────────────────┘
[avpodstrechnyy@2mph-etcd01n1 ~]$
```

## PostgreSQL & Patroni

Развернут PostgreSQL в отказоустойчивой кластерной конфигурации из двух узлов с синхронной репликацией. Служба Patroni работает на всех виртуальных машинах, относящихся к кластеру:

```bash
[avpodstrechnyy@2mph-pg01n1 ~]$ cat /etc/environment
#!/bin/bash
export PATRONI_SCOPE=mephi-pg01
export PATRONICTL_CONFIG_FILE=/etc/patroni/patroni.yml
[avpodstrechnyy@2mph-pg01n1 ~]$
[avpodstrechnyy@2mph-pg01n1 ~]$ patronictl list
+ Cluster: mephi-pg01 (7718137640907380373) -----------+----+-------------+-----+------------+-----+
| Member      | Host        | Role         | State     | TL | Receive LSN | Lag | Replay LSN | Lag |
+-------------+-------------+--------------+-----------+----+-------------+-----+------------+-----+
| 2mph-pg01n1 | 2mph-pg01n1 | Leader       | running   |  7 |             |     |            |     |
| 2mph-pg01n2 | 2mph-pg01n2 | Sync Standby | streaming |  7 |  0/170002E0 |   0 | 0/170002E0 |   0 |
+-------------+-------------+--------------+-----------+----+-------------+-----+------------+-----+
[avpodstrechnyy@2mph-pg01n1 ~]$ patronictl show-config
failsafe_mode: true
loop_wait: 10
maximum_lag_on_failover: 1048576
postgresql:
  parameters:
    listen_addresses: 0.0.0.0
    max_connections: 250
    max_locks_per_transaction: 256
    max_pred_locks_per_transaction: 256
    max_prepared_transactions: 256
    max_worker_processes: 8
    synchronous_commit: 'on'
    track_commit_timestamp: false
    wal_level: replica
    wal_log_hints: true
  use_pg_rewind: true
  use_slots: true
retry_timeout: 110
synchronous_mode: true
synchronous_mode_strict: false
synchronous_node_count: 1
ttl: 240

[avpodstrechnyy@2mph-pg01n1 ~]$
```

Проверка переключения лидера кластера - корректна:

```bash
[postgres@2mph-pg01n2 ~]$ patronictl switchover
Current cluster topology
+ Cluster: mephi-pg01 (7718137640907380373) -----------+----+-------------+-----+------------+-----+
| Member      | Host        | Role         | State     | TL | Receive LSN | Lag | Replay LSN | Lag |
+-------------+-------------+--------------+-----------+----+-------------+-----+------------+-----+
| 2mph-pg01n1 | 2mph-pg01n1 | Sync Standby | streaming |  8 |  0/1A0002B8 |   0 | 0/1A0002B8 |   0 |
| 2mph-pg01n2 | 2mph-pg01n2 | Leader       | running   |  8 |             |     |            |     |
+-------------+-------------+--------------+-----------+----+-------------+-----+------------+-----+
Primary [2mph-pg01n2]:
Candidate ['2mph-pg01n1'] []: 2mph-pg01n1
When should the switchover take place (e.g. 2026-12-12T01:49 )  [now]:
Are you sure you want to switchover cluster mephi-pg01, demoting current leader 2mph-pg01n2? [y/N]: y
2026-12-12 00:49:58.48856 Successfully switched over to "2mph-pg01n1"
+ Cluster: mephi-pg01 (7718137640907380373) ----+----+-------------+-----+------------+-----+
| Member      | Host        | Role    | State   | TL | Receive LSN | Lag | Replay LSN | Lag |
+-------------+-------------+---------+---------+----+-------------+-----+------------+-----+
| 2mph-pg01n1 | 2mph-pg01n1 | Leader  | running |  9 |             |     |            |     |
| 2mph-pg01n2 | 2mph-pg01n2 | Replica | stopped |    |     unknown |     |    unknown |     |
+-------------+-------------+---------+---------+----+-------------+-----+------------+-----+
[postgres@2mph-pg01n2 ~]$ sleep 10; patronictl list
+ Cluster: mephi-pg01 (7718137640907380373) -----------+----+-------------+-----+------------+-----+
| Member      | Host        | Role         | State     | TL | Receive LSN | Lag | Replay LSN | Lag |
+-------------+-------------+--------------+-----------+----+-------------+-----+------------+-----+
| 2mph-pg01n1 | 2mph-pg01n1 | Leader       | running   |  9 |             |     |            |     |
| 2mph-pg01n2 | 2mph-pg01n2 | Sync Standby | streaming |  9 |  0/1B000270 |   0 | 0/1B000270 |   0 |
+-------------+-------------+--------------+-----------+----+-------------+-----+------------+-----+
[postgres@2mph-pg01n2 ~]$
```

## Настройки СУБД

В целях первичной базовой настройки в кластере баз данных применены следующие параметры исходя из профессионального опыта, особенностей размещения виртуальной машины и известных рекомендаций.

Здесь приведены только ключевые параметры, оказывающие значительное влияние на производительность СУБД:

```ini
# Memory configuration
work_mem = 32MB
temp_buffers = 16MB
max_connections = 250
shared_buffers = 969MB
effective_cache_size = 2907MB
maintenance_work_mem = 242MB
autovacuum_work_mem = 121MB
# Vacuum and bgwriter configuration
autovacuum_max_workers = 4
vacuum_cost_limit = 400
autovacuum_naptime = 20s
autovacuum_vacuum_insert_scale_factor = '0.01'
autovacuum_analyze_scale_factor = '0.005'
bgwriter_delay = 20ms
bgwriter_lru_multiplier = '4.0'
bgwriter_lru_maxpages = 4000
autovacuum_vacuum_scale_factor = '0.01'
# Additional configuration
effective_io_concurrency = 500
random_page_cost = '1.1'
autoprepare_threshold = 2
plan_cache_lru_memsize = 100MB
generic_plan_fuzz_factor = '0.9'
enable_background_freezer = on
```

## Резервное копирование

Реализовано резервное копирование кластера СУБД с помощью bash-скрипта:

```bash
#!/usr/bin/bash
# скрипт для выполнения резервной копии кластера СУБД

DB_HOST=localhost
DB_PORT=5432
DB_NAME=postgres
BACKUP_DIR=/backup/basebackup_archive
BACKUP_USER=backup

# в учебных целях для имитации забора резервной копии в хранилище резервных копий
# перед созданием резервной копии удаляем содержимое целевой папки,
# имитируя забор РК
rm -rf $BACKUP_DIR/*

echo "$(date) - запущен pg_basebackup"
/usr/pgsql-18/bin/pg_basebackup \
    --pgdata="$BACKUP_DIR" \
    --format=tar \
    --wal-method=stream \
    --dbname="host=$DB_HOST port=$DB_PORT user=$BACKUP_USER dbname=$DB_NAME" \
    --no-password \
    --verbose && \
    echo "$(date) - выполнен pg_basebackup" || echo "$(date) - выполнено неуспешно"
```

В 3 часа ночи ежесуточно запускается создание резервной копии с помощью скрипта в домашней директории пользователя postgres:

```bash
[postgres@2mph-pg01n1 ~]$ crontab -l
* 3 * * * /var/lib/pgsql/scripts/scripts/basebackup.sh >> /log/basebackup.log 2>&1
[postgres@2mph-pg01n1 ~]$
```

Для того, чтобы была возможность восстановить данные на момент времени в прошлом (PITR) - настроена архивация журналов предзаписи (wal-файлов) по пути `/backup/wal_archive`:

```bash
postgres=# select * from pg_stat_archiver \gx
-[ RECORD 1 ]------+------------------------------
archived_count     | 1
last_archived_wal  | 0000000D0000000000000022
last_archived_time | 2026-12-18 21:47:28.75347+03
failed_count       | 0
last_failed_wal    |
last_failed_time   |
stats_reset        | 2026-12-18 21:47:17.257406+03

postgres=#
\q
[postgres@2mph-pg01n1 ~]$ ls -l /backup/wal_archive/
итого 32768
-rw-------. 1 postgres postgres 16777216 дек 18 21:45 0000000D0000000000000021
-rw-------. 1 postgres postgres 16777216 дек 18 21:47 0000000D0000000000000022
[postgres@2mph-pg01n1 ~]$ psql -c 'show archive_command'
       archive_command
------------------------------
 cp %p /backup/wal_archive/%f
(1 строка)

[postgres@2mph-pg01n1 ~]$
```

## Подключение приложения

Если воспользоваться [docker-compose-pg.yml](/docker-compose-pg.yml) и строку подключения к СУБД заменить на корректную для текущей инфраструктуры - то имеется возможность приложение, запущенное внутри Docker, подключить к кластеру баз данных, который находится отдельно от Docker. Например, как в описываемом сценарии, на отдельной виртуальной машине или сервере.

Сейчас лидером является 2mph-s-pg01n1:

```bash
[avpodstrechnyy@2mph-pg01n1 ~]$ patronictl list
+ Cluster: mephi-pg01 (7718137640907380373) -----------+----+-------------+-----+------------+-----+
| Member      | Host        | Role         | State     | TL | Receive LSN | Lag | Replay LSN | Lag |
+-------------+-------------+--------------+-----------+----+-------------+-----+------------+-----+
| 2mph-pg01n1 | 2mph-pg01n1 | Leader       | running   | 13 |             |     |            |     |
| 2mph-pg01n2 | 2mph-pg01n2 | Sync Standby | streaming | 13 |  0/1F0037D8 |   0 | 0/1F0037D8 |   0 |
+-------------+-------------+--------------+-----------+----+-------------+-----+------------+-----+
[avpodstrechnyy@2mph-pg01n1 ~]$
```

### Особенности виртуального IP

На лидере автоматически поднят виртуальный IP-адрес `10.17.0.27`. IP адрес поднимается службой `vip-manager.service` только на лидере кластера СУБД. Это дает позволяет "нацелить" приложение на один конкретный IP адрес кластера баз данных, а контроль лидера кластера осуществляется отдельно и без влияния на доступность приложения. В случае, если СУБД на лидере кластера нештатно остановится - Patroni автоматически сделает синхронную реплику лидером кластера, а `vip-manager` поднимет на ней этот виртуальный IP адрес. Так достигается отказоустойчивость и высокая доступность и SLA приложения для пользователей, заказчиков и клиентов.

```bash
[avpodstrechnyy@2mph-pg01n1 ~]$ ip a
1: lo: <LOOPBACK,UP,LOWER_UP> mtu 65536 qdisc noqueue state UNKNOWN group default qlen 1000
    link/loopback 00:00:00:00:00:00 brd 00:00:00:00:00:00
    inet 127.0.0.1/8 scope host lo
       valid_lft forever preferred_lft forever
    inet6 ::1/128 scope host noprefixroute
       valid_lft forever preferred_lft forever
2: ens160: <BROADCAST,MULTICAST,UP,LOWER_UP> mtu 1500 qdisc mq state UP group default qlen 1000
    link/ether 00:0c:29:7b:ca:2b brd ff:ff:ff:ff:ff:ff
    altname enp3s0
    inet 10.17.0.25/32 scope global noprefixroute ens160
       valid_lft forever preferred_lft forever
    inet 10.17.0.27/24 scope global ens160
       valid_lft forever preferred_lft forever
    inet6 fe80::20c:29ff:fe7b:ca2b/64 scope link noprefixroute
       valid_lft forever preferred_lft forever
[avpodstrechnyy@2mph-pg01n1 ~]$
```

Приложение запущено, оно успешно подключено к СУБД, о чем свидетельствуют строки с PID `1158` и `1161`.

```bash
[avpodstrechnyy@2mph-pg01n1 ~]$ ps -fu postgres
UID          PID    PPID  C STIME TTY          TIME CMD
postgres     899       1  0 20:56 ?        00:00:01 /usr/bin/python3 -sP /bin/patroni /etc/patroni/patroni.yml
postgres    1086       1  0 20:56 ?        00:00:00 /usr/pgsql-18/bin/postgres -D /data/pg_data --config-file=/data/pg_data/postgresql.conf --listen_addresses=0.0.0.0 --port=5432 --cluster_name=mephi-pg01 --wal_level=replica --hot_standby=on --max_connections=250 --max_wal_senders=10 --max_prepared_transactions=256 --max_locks_per_transaction=256 --track_commit_timestamp=False --max_replication_slots=10 --max_worker_processes=8 --wal_log_hints=True
postgres    1089    1086  0 20:56 ?        00:00:00 postgres: mephi-pg01: logger
postgres    1090    1086  0 20:56 ?        00:00:00 postgres: mephi-pg01: checkpointer
postgres    1091    1086  0 20:56 ?        00:00:00 postgres: mephi-pg01: background writer
postgres    1093    1086  0 20:56 ?        00:00:00 postgres: mephi-pg01: io worker 0
postgres    1094    1086  0 20:56 ?        00:00:00 postgres: mephi-pg01: io worker 1
postgres    1095    1086  0 20:56 ?        00:00:00 postgres: mephi-pg01: io worker 2
postgres    1103    1086  0 20:56 ?        00:00:00 postgres: mephi-pg01: postgres postgres 127.0.0.1(43330) idle
postgres    1136    1086  0 21:06 ?        00:00:00 postgres: mephi-pg01: postgres postgres 127.0.0.1(56400) idle
postgres    1145    1086  0 21:06 ?        00:00:00 postgres: mephi-pg01: walwriter
postgres    1146    1086  0 21:06 ?        00:00:00 postgres: mephi-pg01: autovacuum launcher
postgres    1147    1086  0 21:06 ?        00:00:00 postgres: mephi-pg01: background freezer
postgres    1148    1086  0 21:06 ?        00:00:00 postgres: mephi-pg01: archiver last was 0000000C000000000000001F.partial
postgres    1149    1086  0 21:06 ?        00:00:00 postgres: mephi-pg01: logical replication launcher
postgres    1158    1086  0 21:06 ?        00:00:00 postgres: mephi-pg01: friends_user friends_db 10.17.0.24(36156) idle
postgres    1161    1086  0 21:06 ?        00:00:00 postgres: mephi-pg01: friends_user friends_db 10.17.0.24(55806) idle
postgres    1167    1086  0 21:07 ?        00:00:00 postgres: mephi-pg01: walsender replicator 10.17.0.26(50898) streaming 0/1F0037D8
[avpodstrechnyy@2mph-pg01n1 ~]$
```
