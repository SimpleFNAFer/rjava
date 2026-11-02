.PHONY: run compile benchmark benchmark-build benchmark-no-delay benchmark-delay clean

run: compile
	mvn -q exec:java -Dexec.mainClass=zerql.Main

compile:
	mvn -q compile

benchmark: benchmark-no-delay benchmark-delay

benchmark-build:
	mvn -q package

benchmark-no-delay: benchmark-build
	java -jar target/benchmarks.jar -p elementCount=100,1000,2000,3000,5000,10000,50000,100000,250000 -p delayNanos=0 -rf csv -rff target/jmh-no-delay.csv

benchmark-delay: benchmark-build
	java -jar target/benchmarks.jar -p elementCount=1,2,4,8,16,32,64,128 -p delayNanos=1000000 -rf csv -rff target/jmh-delay.csv

clean:
	mvn -q clean
