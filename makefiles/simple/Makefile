# Graphe en losange : input.txt -> (left.txt, right.txt) -> final.txt
all: final.txt

final.txt: left.txt right.txt
	cat left.txt right.txt > final.txt
	wc -l final.txt

left.txt: input.txt
	sed 's/^/L: /' input.txt > left.txt

right.txt: input.txt
	sed 's/^/R: /' input.txt > right.txt
