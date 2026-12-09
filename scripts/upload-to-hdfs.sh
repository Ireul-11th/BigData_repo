#!/usr/bin/env bash
set -e
W=/smartcalendar
hdfs dfs -mkdir -p $W/input/announcements $W/input/emails $W/labeled
hdfs dfs -put -f data/merged/*.tsv $W/input/announcements/
hdfs dfs -ls $W/input/announcements
