# Performances brutes — Pekko (Artery TCP) sur Grid'5000

Généré automatiquement par `analysis/analyse_raw.py`.

## Ping-pong (latence / débit)

- **file** : RTT = T(1 o) = **971.8 µs** (latence ≈ RTT/2 = 485.9 µs) ; ajustement affine T(N) = 1560.4 µs + N / B avec **B = 414 Mo/s (3.31 Gbit/s)** ; débit apparent max 632 Mo/s
- **mem** : RTT = T(1 o) = **810.8 µs** (latence ≈ RTT/2 = 405.4 µs) ; ajustement affine T(N) = 1488.4 µs + N / B avec **B = 599 Mo/s (4.79 Gbit/s)** ; débit apparent max 603 Mo/s

![T(N)](fig_pingpong_time.png)
![débit](fig_pingpong_bw.png)

| mode | taille | n | médiane (µs) | moyenne (µs) | IC95 ± (µs) | min (µs) | max (µs) | débit (Mo/s) |
|---|---|---|---|---|---|---|---|---|
| file | 1 o | 30 | 971.8 | 4711 | 2830 | 670.7 | 2.115e+04 | nan |
| file | 2 o | 30 | 1099 | 4835 | 2836 | 663.4 | 2.3e+04 | 0.01573 |
| file | 4 o | 30 | 1057 | 3712 | 2439 | 756.4 | 2.637e+04 | 0.04714 |
| file | 8 o | 30 | 983.3 | 5022 | 2775 | 699.4 | 2.269e+04 | 0.6967 |
| file | 16 o | 30 | 1037 | 2311 | 1410 | 682.1 | 2.028e+04 | 0.2471 |
| file | 32 o | 30 | 995.8 | 3943 | 2563 | 757.7 | 2.408e+04 | 1.334 |
| file | 64 o | 30 | 1128 | 1903 | 788.5 | 745.2 | 7668 | 0.4102 |
| file | 128 o | 30 | 975 | 2963 | 1910 | 640.1 | 1.971e+04 | 40.76 |
| file | 256 o | 30 | 969.2 | 2610 | 1836 | 760.7 | 1.93e+04 | nan |
| file | 512 o | 30 | 983.9 | 1707 | 1304 | 723.4 | 2.002e+04 | 42.29 |
| file | 1 Kio | 30 | 1061 | 4049 | 2615 | 694.6 | 2.355e+04 | 11.52 |
| file | 2 Kio | 30 | 975.1 | 2735 | 1833 | 701.4 | 2.37e+04 | 631.8 |
| file | 4 Kio | 30 | 1121 | 4299 | 2318 | 725.3 | 2.195e+04 | 27.5 |
| file | 8 Kio | 30 | 1046 | 2569 | 1315 | 785.5 | 1.389e+04 | 110.1 |
| file | 16 Kio | 30 | 1075 | 3097 | 2054 | 753.1 | 2.307e+04 | 158.3 |
| file | 32 Kio | 30 | 1228 | 4364 | 2592 | 909.3 | 2.405e+04 | 127.8 |
| file | 64 Kio | 30 | 1413 | 3915 | 2295 | 993.7 | 2.4e+04 | 148.4 |
| file | 128 Kio | 30 | 1831 | 3810 | 2101 | 1409 | 2.073e+04 | 152.6 |
| file | 256 Kio | 30 | 2532 | 3830 | 1418 | 1978 | 1.988e+04 | 168.1 |
| file | 512 Kio | 30 | 3869 | 4500 | 1002 | 3274 | 1.799e+04 | 180.9 |
| file | 1 Mio | 30 | 6535 | 8574 | 1695 | 5843 | 2.202e+04 | 188.5 |
| file | 2 Mio | 30 | 1.026e+04 | 1.219e+04 | 1725 | 8440 | 2.571e+04 | 225.8 |
| file | 4 Mio | 30 | 1.579e+04 | 1.69e+04 | 1401 | 1.357e+04 | 2.95e+04 | 283 |
| file | 8 Mio | 30 | 2.324e+04 | 2.417e+04 | 1300 | 2.062e+04 | 3.576e+04 | 376.6 |
| file | 16 Mio | 30 | 4.002e+04 | 3.999e+04 | 1248 | 3.227e+04 | 4.586e+04 | 429.7 |
| file | 32 Mio | 30 | 7.833e+04 | 7.884e+04 | 1981 | 6.73e+04 | 9.015e+04 | 433.8 |
| file | 64 Mio | 30 | 1.656e+05 | 1.642e+05 | 2772 | 1.421e+05 | 1.752e+05 | 407.7 |
| mem | 1 o | 30 | 810.8 | 849.1 | 76.02 | 538.7 | 1520 | nan |
| mem | 2 o | 30 | 812.7 | 858.6 | 87.2 | 590 | 1579 | 1.083 |
| mem | 4 o | 30 | 801.1 | 827.6 | 55.48 | 573.5 | 1155 | nan |
| mem | 8 o | 30 | 839.3 | 856.4 | 58.22 | 546.8 | 1200 | 0.2808 |
| mem | 16 o | 30 | 782.7 | 887.3 | 119.1 | 560.2 | 1966 | nan |
| mem | 32 o | 30 | 775.9 | 824.1 | 71.36 | 542 | 1169 | nan |
| mem | 64 o | 30 | 787.5 | 830.2 | 60.35 | 566.5 | 1319 | nan |
| mem | 128 o | 30 | 790 | 830.1 | 71.22 | 541 | 1327 | nan |
| mem | 256 o | 30 | 804.8 | 832.1 | 76.17 | 560.5 | 1357 | nan |
| mem | 512 o | 30 | 752.2 | 790.4 | 53.55 | 554.5 | 1232 | nan |
| mem | 1 Kio | 30 | 767.2 | 835.6 | 63.87 | 573.2 | 1311 | nan |
| mem | 2 Kio | 30 | 799.3 | 834.1 | 70.74 | 550.1 | 1293 | nan |
| mem | 4 Kio | 30 | 869.9 | 893.3 | 85.86 | 515.8 | 1452 | 69.36 |
| mem | 8 Kio | 30 | 840.6 | 854 | 66.8 | 606.5 | 1567 | 274.7 |
| mem | 16 Kio | 30 | 862.9 | 930.9 | 95.19 | 559.3 | 1791 | 314.8 |
| mem | 32 Kio | 30 | 922.2 | 993.5 | 94.69 | 692.7 | 1440 | 294.2 |
| mem | 64 Kio | 30 | 1064 | 1057 | 56.47 | 833.5 | 1342 | 259.3 |
| mem | 128 Kio | 30 | 1282 | 1308 | 58.29 | 1060 | 1857 | 277.9 |
| mem | 256 Kio | 30 | 1785 | 1786 | 76.53 | 1433 | 2313 | 269 |
| mem | 512 Kio | 30 | 2715 | 2684 | 83.05 | 2244 | 3021 | 275.3 |
| mem | 1 Mio | 30 | 4450 | 4580 | 205.1 | 3558 | 6352 | 288.2 |
| mem | 2 Mio | 30 | 7336 | 7521 | 353.2 | 6396 | 1.116e+04 | 321.4 |
| mem | 4 Mio | 30 | 1.16e+04 | 1.191e+04 | 489.1 | 1.035e+04 | 1.543e+04 | 388.9 |
| mem | 8 Mio | 30 | 1.884e+04 | 1.884e+04 | 489.6 | 1.556e+04 | 2.097e+04 | 465.3 |
| mem | 16 Mio | 30 | 3.291e+04 | 3.344e+04 | 1008 | 2.87e+04 | 4.056e+04 | 522.7 |
| mem | 32 Mio | 30 | 5.71e+04 | 5.732e+04 | 1054 | 5.285e+04 | 6.453e+04 | 596.1 |
| mem | 64 Mio | 30 | 1.122e+05 | 1.141e+05 | 2907 | 1.037e+05 | 1.385e+05 | 602.6 |

## Lanceur de processus

![lanceur](fig_launcher.png)

| mode | cmd | mesure | n | médiane (ms) | moyenne (ms) | IC95 ± (ms) | min (ms) | max (ms) |
|---|---|---|---|---|---|---|---|---|
| local | true | total vu du maître | 100 | 1.969 | 1.989 | 0.02353 | 1.77 | 2.522 |
| remote | true | total vu du maître | 100 | 5.72 | 5.828 | 0.1327 | 4.74 | 8.677 |
| remote | true | fork+exec+wait sur le worker | 100 | 2.024 | 2.112 | 0.05252 | 1.783 | 2.825 |
| remote | true | surcoût intergiciel | 100 | 3.636 | 3.716 | 0.1111 | 2.784 | 5.981 |

## NFS

![nfs](fig_nfs.png)

| op | taille | n | médiane (ms) | IC95 ± (ms) | min (ms) | max (ms) | débit (Mo/s) |
|---|---|---|---|---|---|---|---|
| read | 1 o | 10 | 4.921 | 0.1273 | 4.529 | 5.13 | nan |
| read | 1 Kio | 10 | 4.9 | 0.09089 | 4.646 | 5.068 | 0.209 |
| read | 64 Kio | 10 | 5.264 | 0.1675 | 4.965 | 5.833 | 12.45 |
| read | 1 Mio | 10 | 7.284 | 0.2158 | 7 | 7.821 | 143.9 |
| read | 16 Mio | 10 | 23.42 | 1.101 | 21.29 | 25.36 | 716.4 |
| read | 64 Mio | 10 | 67.75 | 2.424 | 65.81 | 74.6 | 990.6 |
| write | 1 o | 10 | 4.201 | 0.3667 | 3.97 | 5.683 | nan |
| write | 1 Kio | 10 | 4.281 | 0.1789 | 3.979 | 4.903 | 0.2392 |
| write | 64 Kio | 10 | 4.573 | 0.2141 | 4.183 | 5.107 | 14.33 |
| write | 1 Mio | 10 | 7.8 | 0.3001 | 7.273 | 8.675 | 134.4 |
| write | 16 Mio | 10 | 32.86 | 0.6431 | 31.56 | 34.66 | 510.5 |
| write | 64 Mio | 10 | 101.5 | 3.786 | 93.61 | 109.9 | 661.1 |

## Paramètres des mesures (metadata.txt)

```
## pingpong-mem
date: 2026-11-17T22:38:49+01:00
git_sha: none
git_modified_files: 0
site: lille.grid5000.fr
oar_job_id: 2249967
nodes: chiclet-5.lille.grid5000.fr chiclet-6.lille.grid5000.fr 
cpu: AMD EPYC 7301 16-Core Processor x 64
net_iface: auto
java: openjdk version "25.0.5" 2026-10-20
java_opts: -Xms1g -Xmx8g -XX:+UseParallelGC
params: mode=mem A=chiclet-5.lille.grid5000.fr(172.16.39.5) B=chiclet-6.lille.grid5000.fr(172.16.39.6) sizes=1:67108864:x2 reps=30 warmup=500 chunk=1048576

## pingpong-file
date: 2026-11-17T22:39:09+01:00
git_sha: none
git_modified_files: 0
site: lille.grid5000.fr
oar_job_id: 2249967
nodes: chiclet-5.lille.grid5000.fr chiclet-6.lille.grid5000.fr 
cpu: AMD EPYC 7301 16-Core Processor x 64
net_iface: auto
java: openjdk version "25.0.5" 2026-10-20
java_opts: -Xms1g -Xmx8g -XX:+UseParallelGC
params: mode=file A=chiclet-5.lille.grid5000.fr(172.16.39.5) B=chiclet-6.lille.grid5000.fr(172.16.39.6) sizes=1:67108864:x2 reps=30 warmup=500 chunk=1048576

## launcher
date: 2026-11-17T22:39:35+01:00
git_sha: none
git_modified_files: 0
site: lille.grid5000.fr
oar_job_id: 2249967
nodes: chiclet-5.lille.grid5000.fr chiclet-6.lille.grid5000.fr 
cpu: AMD EPYC 7301 16-Core Processor x 64
net_iface: auto
java: openjdk version "25.0.5" 2026-10-20
java_opts: -Xms1g -Xmx8g -XX:+UseParallelGC
params: cmd=true A=chiclet-5.lille.grid5000.fr(172.16.39.5) B=chiclet-6.lille.grid5000.fr(172.16.39.6) reps=100 warmup=10

## nfs
date: 2026-11-17T22:39:39+01:00
git_sha: none
git_modified_files: 0
site: lille.grid5000.fr
oar_job_id: 2249967
nodes: chiclet-5.lille.grid5000.fr chiclet-6.lille.grid5000.fr 
cpu: AMD EPYC 7301 16-Core Processor x 64
net_iface: auto
java: openjdk version "25.0.5" 2026-10-20
java_opts: -Xms1g -Xmx8g -XX:+UseParallelGC
params: A=chiclet-5.lille.grid5000.fr B=chiclet-6.lille.grid5000.fr sizes=1 1024 65536 1048576 16777216 67108864 reps=10

```
