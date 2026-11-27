@echo off
if not exist out mkdir out
javac -d out src\main\java\com\ecosmart\*.java
java -cp out com.ecosmart.EcoSmartServer
