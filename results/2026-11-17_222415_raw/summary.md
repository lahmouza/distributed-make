# Performances brutes — Pekko (Artery TCP) sur Grid'5000

Généré automatiquement par `analysis/analyse_raw.py results\2026-11-17_222415_raw`.

## Ping-pong (latence / débit)

- **file** : RTT = T(1 o) = **3612.1 µs** (latence ≈ RTT/2 = 1806.0 µs) ; ajustement affine T(N) = 2441.2 µs + N / B avec **B = 427 Mo/s (3.42 Gbit/s)** ; débit apparent max 485 Mo/s
- **mem** : RTT = T(1 o) = **3194.8 µs** (latence ≈ RTT/2 = 1597.4 µs) ; ajustement affine T(N) = 2268.2 µs + N / B avec **B = 576 Mo/s (4.61 Gbit/s)** ; débit apparent max 1141 Mo/s

![T(N)](fig_pingpong_time.png)
![débit](fig_pingpong_bw.png)

| mode | taille | n | médiane (µs) | moyenne (µs) | IC95 ± (µs) | min (µs) | max (µs) | débit (Mo/s) |
|---|---|---|---|---|---|---|---|---|
| file | 1 o | 30 | 3612 | 3640 | 205.6 | 2883 | 4865 | nan |
| file | 2 o | 30 | 3177 | 3143 | 154.7 | 2409 | 4064 | nan |
| file | 4 o | 30 | 2541 | 2627 | 121.8 | 2169 | 3323 | nan |
| file | 8 o | 30 | 2504 | 2714 | 466.3 | 1803 | 8686 | nan |
| file | 16 o | 30 | 2135 | 2161 | 68.34 | 1832 | 2740 | nan |
| file | 32 o | 30 | 2084 | 2152 | 137.3 | 1676 | 3348 | nan |
| file | 64 o | 30 | 2087 | 2144 | 133 | 1685 | 2927 | nan |
| file | 128 o | 30 | 1630 | 1969 | 263.2 | 1344 | 4104 | nan |
| file | 256 o | 30 | 1611 | 1593 | 39.11 | 1395 | 1813 | nan |
| file | 512 o | 30 | 1668 | 1621 | 46.98 | 1329 | 1833 | nan |
| file | 1 Kio | 30 | 1658 | 1863 | 203.6 | 1345 | 3306 | nan |
| file | 2 Kio | 30 | 1423 | 1410 | 30.87 | 1270 | 1589 | nan |
| file | 4 Kio | 30 | 1370 | 1385 | 48.46 | 1186 | 1756 | nan |
| file | 8 Kio | 30 | 1504 | 1643 | 209.7 | 1220 | 4022 | nan |
| file | 16 Kio | 30 | 1455 | 1749 | 312.1 | 1265 | 5805 | nan |
| file | 32 Kio | 30 | 1381 | 1514 | 114.1 | 1189 | 2231 | nan |
| file | 64 Kio | 30 | 1674 | 1831 | 179.6 | 1414 | 3459 | nan |
| file | 128 Kio | 30 | 2147 | 2322 | 154.5 | 1865 | 3760 | nan |
| file | 256 Kio | 30 | 3477 | 3498 | 221 | 2357 | 4505 | nan |
| file | 512 Kio | 30 | 4786 | 4937 | 176.8 | 4329 | 5951 | 446.6 |
| file | 1 Mio | 30 | 7494 | 7919 | 689.9 | 6550 | 1.453e+04 | 270.1 |
| file | 2 Mio | 30 | 1.038e+04 | 1.064e+04 | 545 | 9264 | 1.561e+04 | 309.6 |
| file | 4 Mio | 30 | 1.571e+04 | 1.598e+04 | 488.9 | 1.461e+04 | 2.127e+04 | 346.8 |
| file | 8 Mio | 30 | 2.585e+04 | 2.607e+04 | 1123 | 2.193e+04 | 3.537e+04 | 377.3 |
| file | 16 Mio | 30 | 4.09e+04 | 4.199e+04 | 1356 | 3.746e+04 | 5.046e+04 | 449.9 |
| file | 32 Mio | 30 | 7.281e+04 | 7.438e+04 | 1872 | 6.588e+04 | 8.729e+04 | 484.9 |
| file | 64 Mio | 30 | 1.629e+05 | 1.65e+05 | 2814 | 1.509e+05 | 1.903e+05 | 421.2 |
| mem | 1 o | 30 | 3195 | 3480 | 258.4 | 2707 | 5184 | nan |
| mem | 2 o | 30 | 2683 | 2742 | 195.3 | 2023 | 4158 | nan |
| mem | 4 o | 30 | 2082 | 2180 | 128.4 | 1726 | 2895 | nan |
| mem | 8 o | 30 | 2151 | 2468 | 552.5 | 1532 | 9626 | nan |
| mem | 16 o | 30 | 1740 | 1784 | 48.17 | 1615 | 2168 | nan |
| mem | 32 o | 30 | 1765 | 1844 | 92.52 | 1609 | 2751 | nan |
| mem | 64 o | 30 | 1641 | 1782 | 130.5 | 1461 | 2833 | nan |
| mem | 128 o | 30 | 1519 | 1707 | 175.2 | 1268 | 2817 | nan |
| mem | 256 o | 30 | 1333 | 1347 | 50.91 | 1147 | 1670 | nan |
| mem | 512 o | 30 | 1369 | 1360 | 47.88 | 1109 | 1726 | nan |
| mem | 1 Kio | 30 | 1456 | 1645 | 174.8 | 1122 | 2880 | nan |
| mem | 2 Kio | 30 | 1268 | 1268 | 24.99 | 1143 | 1390 | nan |
| mem | 4 Kio | 30 | 1190 | 1236 | 94.48 | 956.1 | 2369 | nan |
| mem | 8 Kio | 30 | 1181 | 1267 | 87.67 | 1071 | 2292 | nan |
| mem | 16 Kio | 30 | 1316 | 1614 | 409 | 972.5 | 6598 | nan |
| mem | 32 Kio | 30 | 1103 | 1134 | 41.25 | 975 | 1458 | nan |
| mem | 64 Kio | 30 | 1275 | 1420 | 174 | 1056 | 3182 | nan |
| mem | 128 Kio | 30 | 1524 | 1709 | 149.5 | 1372 | 2643 | nan |
| mem | 256 Kio | 30 | 2508 | 2611 | 243 | 1822 | 4498 | nan |
| mem | 512 Kio | 30 | 3654 | 3749 | 196.4 | 3017 | 5373 | 1141 |
| mem | 1 Mio | 30 | 4893 | 5372 | 493.9 | 4474 | 1.162e+04 | 617.4 |
| mem | 2 Mio | 30 | 8179 | 8367 | 507 | 7180 | 1.442e+04 | 420.8 |
| mem | 4 Mio | 30 | 1.242e+04 | 1.292e+04 | 715.5 | 1.09e+04 | 1.923e+04 | 454.9 |
| mem | 8 Mio | 30 | 1.979e+04 | 2.004e+04 | 1264 | 1.552e+04 | 2.597e+04 | 505.5 |
| mem | 16 Mio | 30 | 3.396e+04 | 3.35e+04 | 1175 | 2.761e+04 | 4.233e+04 | 545.4 |
| mem | 32 Mio | 30 | 6.264e+04 | 6.242e+04 | 1490 | 5.208e+04 | 7.095e+04 | 564.4 |
| mem | 64 Mio | 30 | 1.165e+05 | 1.154e+05 | 3261 | 9.658e+04 | 1.337e+05 | 592.4 |

## Lanceur de processus

![lanceur](fig_launcher.png)

| mode | cmd | mesure | n | médiane (ms) | moyenne (ms) | IC95 ± (ms) | min (ms) | max (ms) |
|---|---|---|---|---|---|---|---|---|
| local | true | total vu du maître | 100 | 1.936 | 1.947 | 0.01961 | 1.808 | 2.503 |
| remote | true | total vu du maître | 100 | 5.881 | 5.888 | 0.1254 | 4.415 | 7.629 |
| remote | true | fork+exec+wait sur le worker | 100 | 2.121 | 2.158 | 0.04594 | 1.78 | 2.819 |
| remote | true | surcoût intergiciel | 100 | 3.731 | 3.731 | 0.1055 | 2.614 | 5.345 |

## NFS

![nfs](fig_nfs.png)

| op | taille | n | médiane (ms) | IC95 ± (ms) | min (ms) | max (ms) | débit (Mo/s) |
|---|---|---|---|---|---|---|---|
| read | 1 o | 10 | 4.981 | 0.1602 | 4.66 | 5.429 | nan |
| read | 1 Kio | 10 | 4.939 | 0.1422 | 4.519 | 5.228 | 0.2073 |
| read | 64 Kio | 10 | 5.35 | 7.717 | 4.913 | 38.56 | 12.25 |
| read | 1 Mio | 10 | 7.415 | 0.2535 | 7.231 | 8.454 | 141.4 |
| read | 16 Mio | 10 | 23.93 | 0.5332 | 22.45 | 24.78 | 701 |
| read | 64 Mio | 10 | 71.94 | 2.178 | 66.97 | 76.45 | 932.8 |
| write | 1 o | 10 | 4.279 | 0.2582 | 4.118 | 5.352 | nan |
| write | 1 Kio | 10 | 4.189 | 0.09333 | 3.955 | 4.316 | 0.2444 |
| write | 64 Kio | 10 | 5.079 | 4.997 | 4.565 | 25.93 | 12.9 |
| write | 1 Mio | 10 | 8.171 | 0.2984 | 7.738 | 9.145 | 128.3 |
| write | 16 Mio | 10 | 31.31 | 0.4214 | 30.28 | 32.27 | 535.9 |
| write | 64 Mio | 10 | 91.74 | 3.016 | 87.56 | 99.66 | 731.5 |

## Paramètres des mesures (metadata.txt)

```
## pingpong-mem
date: 2026-11-17T22:24:16+01:00
git_sha: none
git_modified_files: 0
site: lille.grid5000.fr
oar_job_id: 2249962
nodes: chiclet-5.lille.grid5000.fr chiclet-6.lille.grid5000.fr chiclet-7.lille.grid5000.fr 
cpu: AMD EPYC 7301 16-Core Processor x 64
net_iface: auto
java: openjdk version "25.0.5" 2026-10-20
java_opts: -Xms1g -Xmx8g -XX:+UseParallelGC
params: mode=mem A=chiclet-5.lille.grid5000.fr(172.16.39.5) B=chiclet-6.lille.grid5000.fr(172.16.39.6) sizes=1:67108864:x2 reps=30 warmup=5 chunk=1048576

## pingpong-file
date: 2026-11-17T22:24:31+01:00
git_sha: none
git_modified_files: 0
site: lille.grid5000.fr
oar_job_id: 2249962
nodes: chiclet-5.lille.grid5000.fr chiclet-6.lille.grid5000.fr chiclet-7.lille.grid5000.fr 
cpu: AMD EPYC 7301 16-Core Processor x 64
net_iface: auto
java: openjdk version "25.0.5" 2026-10-20
java_opts: -Xms1g -Xmx8g -XX:+UseParallelGC
params: mode=file A=chiclet-5.lille.grid5000.fr(172.16.39.5) B=chiclet-6.lille.grid5000.fr(172.16.39.6) sizes=1:67108864:x2 reps=30 warmup=5 chunk=1048576

## launcher
date: 2026-11-17T22:24:50+01:00
git_sha: none
git_modified_files: 0
site: lille.grid5000.fr
oar_job_id: 2249962
nodes: chiclet-5.lille.grid5000.fr chiclet-6.lille.grid5000.fr chiclet-7.lille.grid5000.fr 
cpu: AMD EPYC 7301 16-Core Processor x 64
net_iface: auto
java: openjdk version "25.0.5" 2026-10-20
java_opts: -Xms1g -Xmx8g -XX:+UseParallelGC
params: cmd=true A=chiclet-5.lille.grid5000.fr(172.16.39.5) B=chiclet-6.lille.grid5000.fr(172.16.39.6) reps=100 warmup=10

## nfs
date: 2026-11-17T22:24:54+01:00
git_sha: none
git_modified_files: 0
site: lille.grid5000.fr
oar_job_id: 2249962
nodes: chiclet-5.lille.grid5000.fr chiclet-6.lille.grid5000.fr chiclet-7.lille.grid5000.fr 
cpu: AMD EPYC 7301 16-Core Processor x 64
net_iface: auto
java: openjdk version "25.0.5" 2026-10-20
java_opts: -Xms1g -Xmx8g -XX:+UseParallelGC
params: A=chiclet-5.lille.grid5000.fr B=chiclet-6.lille.grid5000.fr sizes=1 1024 65536 1048576 16777216 67108864 reps=10

```
