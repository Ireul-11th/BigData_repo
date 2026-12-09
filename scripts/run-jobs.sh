#!/usr/bin/env bash
set -e
JAR=${JAR:-target/Big_Data_Schedule-1.0-SNAPSHOT-hadoop.jar}
W=/smartcalendar

hdfs dfs -rm -r -f $W/output
hadoop jar "$JAR" com.smartcalendar.hadoop.extract.ExtractionDriver  $W/input/announcements $W/output/events
hadoop jar "$JAR" com.smartcalendar.hadoop.stats.StatsDriver         $W/output/events       $W/output/stats
hadoop jar "$JAR" com.smartcalendar.hadoop.conflict.ConflictDriver   $W/output/events       $W/output/conflicts

hdfs dfs -cat $W/output/stats/part-r-* | head -20
