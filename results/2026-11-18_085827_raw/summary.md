# Performances brutes — Pekko (Artery TCP) sur Grid'5000

Généré automatiquement par `analysis/analyse_raw.py `.

## Ping-pong (latence / débit)

- **file** : RTT = T(1 o) = **1451.3 µs** (latence ≈ RTT/2 = 725.7 µs) ; ajustement affine T(N) = 535.6 µs + N / B avec **B = 273 Mo/s (2.18 Gbit/s)** ; débit apparent max 387 Mo/s
- **mem** : RTT = T(1 o) = **624.1 µs** (latence ≈ RTT/2 = 312.1 µs) ; ajustement affine T(N) = 1079.3 µs + N / B avec **B = 493 Mo/s (3.95 Gbit/s)** ; débit apparent max 494 Mo/s

![T(N)](fig_pingpong_time.png)
![débit](fig_pingpong_bw.png)

| mode | taille | n | médiane (µs) | moyenne (µs) | IC95 ± (µs) | min (µs) | max (µs) | débit (Mo/s) |
|---|---|---|---|---|---|---|---|---|
| file | 1 o | 30 | 1451 | 5077 | 2846 | 266.2 | 2.447e+04 | nan |
| file | 2 o | 30 | 1473 | 4717 | 2124 | 593.6 | 2.05e+04 | 0.09281 |
| file | 4 o | 30 | 1379 | 4669 | 2823 | 656.6 | 3.112e+04 | nan |
| file | 8 o | 30 | 1520 | 6731 | 3524 | 626.5 | 2.97e+04 | 0.1163 |
| file | 16 o | 30 | 1566 | 3448 | 1943 | 489.5 | 2.36e+04 | 0.1396 |
| file | 32 o | 30 | 1508 | 4875 | 2896 | 297.2 | 2.941e+04 | 0.5665 |
| file | 64 o | 30 | 1449 | 3273 | 1810 | 562.5 | 1.673e+04 | nan |
| file | 128 o | 30 | 1403 | 4491 | 2869 | 478.4 | 3.09e+04 | nan |
| file | 256 o | 30 | 1400 | 3057 | 2191 | 460 | 2.945e+04 | nan |
| file | 512 o | 30 | 1331 | 2558 | 1906 | 261.3 | 2.849e+04 | nan |
| file | 1 Kio | 30 | 1537 | 4205 | 2259 | 429.2 | 2.11e+04 | 11.94 |
| file | 2 Kio | 30 | 1436 | 3251 | 1648 | 484.9 | 1.696e+04 | nan |
| file | 4 Kio | 30 | 1553 | 6501 | 3305 | 519.5 | 3.021e+04 | 40.37 |
| file | 8 Kio | 30 | 1582 | 4290 | 2608 | 481.7 | 3.449e+04 | 62.45 |
| file | 16 Kio | 30 | 1551 | 3313 | 2202 | 381.4 | 2.742e+04 | 163.9 |
| file | 32 Kio | 30 | 1802 | 5141 | 2736 | 608.1 | 2.632e+04 | 93.55 |
| file | 64 Kio | 30 | 1687 | 5438 | 3092 | 778.3 | 3.177e+04 | 278.4 |
| file | 128 Kio | 30 | 2225 | 5135 | 3171 | 1170 | 3.449e+04 | 169.3 |
| file | 256 Kio | 30 | 3111 | 5634 | 2272 | 1643 | 2.476e+04 | 158 |
| file | 512 Kio | 30 | 4309 | 6100 | 2304 | 3048 | 3.359e+04 | 183.5 |
| file | 1 Mio | 30 | 6510 | 9005 | 1927 | 5003 | 2.356e+04 | 207.3 |
| file | 2 Mio | 30 | 8383 | 1.183e+04 | 2730 | 6725 | 3.386e+04 | 302.6 |
| file | 4 Mio | 30 | 1.285e+04 | 1.418e+04 | 1708 | 1.058e+04 | 3.069e+04 | 368.1 |
| file | 8 Mio | 30 | 2.313e+04 | 2.335e+04 | 1677 | 1.784e+04 | 3.946e+04 | 386.9 |
| file | 16 Mio | 30 | 5.237e+04 | 5.202e+04 | 3046 | 3.62e+04 | 6.483e+04 | 329.5 |
| file | 32 Mio | 30 | 1.121e+05 | 1.116e+05 | 4545 | 8.954e+04 | 1.328e+05 | 303.3 |
| file | 64 Mio | 30 | 2.557e+05 | 2.492e+05 | 7136 | 2.136e+05 | 2.809e+05 | 263.9 |
| mem | 1 o | 30 | 624.1 | 633.6 | 73.81 | 282.7 | 1057 | nan |
| mem | 2 o | 30 | 606.6 | 746.5 | 255.4 | 208.4 | 4138 | nan |
| mem | 4 o | 30 | 668.6 | 709.3 | 112.2 | 207.9 | 1277 | 0.08997 |
| mem | 8 o | 30 | 665.9 | 702.1 | 95.11 | 307.2 | 1164 | 0.1914 |
| mem | 16 o | 30 | 665.3 | 790.9 | 226.4 | 262.4 | 3722 | 0.3884 |
| mem | 32 o | 30 | 642.2 | 669.6 | 77.16 | 288.2 | 1171 | 1.769 |
| mem | 64 o | 30 | 646 | 709.7 | 103.3 | 294.4 | 1318 | 2.923 |
| mem | 128 o | 30 | 579.5 | 652.1 | 113.4 | 300.7 | 1447 | nan |
| mem | 256 o | 30 | 519 | 568.1 | 77.56 | 262.1 | 1188 | nan |
| mem | 512 o | 30 | 583.3 | 580.5 | 59.5 | 310.7 | 983.6 | nan |
| mem | 1 Kio | 30 | 636.4 | 691.5 | 92.79 | 274.3 | 1229 | 83.63 |
| mem | 2 Kio | 30 | 690.4 | 678.2 | 59.1 | 393.9 | 1168 | 30.93 |
| mem | 4 Kio | 30 | 681.7 | 736.3 | 97.91 | 351.9 | 1482 | 71.12 |
| mem | 8 Kio | 30 | 693.5 | 708.4 | 86.25 | 330.4 | 1345 | 118.1 |
| mem | 16 Kio | 30 | 710.2 | 733.1 | 83.22 | 438 | 1319 | 190.3 |
| mem | 32 Kio | 30 | 831.4 | 839.2 | 65.03 | 453.8 | 1218 | 158.1 |
| mem | 64 Kio | 30 | 953.8 | 1004 | 110.8 | 608.8 | 1864 | 198.8 |
| mem | 128 Kio | 30 | 1111 | 1244 | 115.8 | 758.7 | 1823 | 269.2 |
| mem | 256 Kio | 30 | 1858 | 1788 | 140.1 | 916.6 | 2324 | 212.5 |
| mem | 512 Kio | 30 | 2704 | 2722 | 193.6 | 1548 | 4043 | 252.1 |
| mem | 1 Mio | 30 | 4733 | 4704 | 202.1 | 3587 | 6050 | 255.2 |
| mem | 2 Mio | 30 | 6906 | 7000 | 263.5 | 5813 | 8966 | 333.8 |
| mem | 4 Mio | 30 | 1.081e+04 | 1.096e+04 | 401.2 | 9427 | 1.341e+04 | 412 |
| mem | 8 Mio | 30 | 1.952e+04 | 1.919e+04 | 830.6 | 1.437e+04 | 2.336e+04 | 444 |
| mem | 16 Mio | 30 | 3.688e+04 | 3.564e+04 | 1671 | 2.465e+04 | 4.08e+04 | 462.7 |
| mem | 32 Mio | 30 | 6.879e+04 | 6.835e+04 | 3051 | 4.764e+04 | 9.003e+04 | 492.2 |
| mem | 64 Mio | 30 | 1.365e+05 | 1.294e+05 | 6629 | 9.126e+04 | 1.541e+05 | 494.1 |

## Lanceur de processus

![lanceur](fig_launcher.png)

| mode | cmd | mesure | n | médiane (ms) | moyenne (ms) | IC95 ± (ms) | min (ms) | max (ms) |
|---|---|---|---|---|---|---|---|---|
| local | true | total vu du maître | 100 | 1.251 | 1.324 | 0.04 | 1.085 | 2.134 |
| remote | true | total vu du maître | 100 | 4.957 | 4.995 | 0.1253 | 3.876 | 6.456 |
| remote | true | fork+exec+wait sur le worker | 100 | 1.185 | 1.212 | 0.02331 | 1.086 | 1.947 |
| remote | true | surcoût intergiciel | 100 | 3.815 | 3.783 | 0.1194 | 2.721 | 5.362 |

## NFS

![nfs](fig_nfs.png)

| op | taille | n | médiane (ms) | IC95 ± (ms) | min (ms) | max (ms) | débit (Mo/s) |
|---|---|---|---|---|---|---|---|
| read | 1 o | 10 | 4.32 | 0.2977 | 3.108 | 4.535 | nan |
| read | 1 Kio | 10 | 3.989 | 0.1396 | 3.671 | 4.275 | 0.2567 |
| read | 64 Kio | 10 | 4.372 | 0.1572 | 4.046 | 4.68 | 14.99 |
| read | 1 Mio | 10 | 6.365 | 0.2627 | 5.777 | 6.897 | 164.7 |
| read | 16 Mio | 10 | 21.24 | 0.4321 | 20.13 | 22.2 | 789.9 |
| read | 64 Mio | 10 | 64.61 | 0.5385 | 63.42 | 65.58 | 1039 |
| write | 1 o | 10 | 4.001 | 0.4917 | 3.397 | 5.885 | nan |
| write | 1 Kio | 10 | 3.768 | 0.2389 | 3.215 | 4.21 | 0.2718 |
| write | 64 Kio | 10 | 4.338 | 0.1861 | 3.971 | 4.798 | 15.11 |
| write | 1 Mio | 10 | 8.434 | 0.3289 | 8.061 | 9.539 | 124.3 |
| write | 16 Mio | 10 | 27.51 | 0.9345 | 25.62 | 30.46 | 609.8 |
| write | 64 Mio | 10 | 86.94 | 1.101 | 86.26 | 91.51 | 771.9 |

## Paramètres des mesures (metadata.txt)

```
## pingpong-mem
date: 2026-11-18T08:58:28+01:00
git_sha: none
git_modified_files: 0
site: grenoble.grid5000.fr
oar_job_id: 3172274
nodes: dahu-1.grenoble.grid5000.fr dahu-11.grenoble.grid5000.fr dahu-12.grenoble.grid5000.fr 
cpu: Intel(R) Xeon(R) Gold 6130 CPU @ 2.10GHz x 64
net_iface: auto
java: openjdk version "25.0.5" 2026-10-20
java_opts: -Xms1g -Xmx8g -XX:+UseParallelGC
params: mode=mem A=dahu-1.grenoble.grid5000.fr(172.18.20.1) B=dahu-11.grenoble.grid5000.fr(172.18.20.11) sizes=1:67108864:x2 reps=30 warmup=500 chunk=1048576

## pingpong-file
date: 2026-11-18T08:58:47+01:00
git_sha: none
git_modified_files: 0
site: grenoble.grid5000.fr
oar_job_id: 3172274
nodes: dahu-1.grenoble.grid5000.fr dahu-11.grenoble.grid5000.fr dahu-12.grenoble.grid5000.fr 
cpu: Intel(R) Xeon(R) Gold 6130 CPU @ 2.10GHz x 64
net_iface: auto
java: openjdk version "25.0.5" 2026-10-20
java_opts: -Xms1g -Xmx8g -XX:+UseParallelGC
params: mode=file A=dahu-1.grenoble.grid5000.fr(172.18.20.1) B=dahu-11.grenoble.grid5000.fr(172.18.20.11) sizes=1:67108864:x2 reps=30 warmup=500 chunk=1048576

## launcher
date: 2026-11-18T08:59:18+01:00
git_sha: none
git_modified_files: 0
site: grenoble.grid5000.fr
oar_job_id: 3172274
nodes: dahu-1.grenoble.grid5000.fr dahu-11.grenoble.grid5000.fr dahu-12.grenoble.grid5000.fr 
cpu: Intel(R) Xeon(R) Gold 6130 CPU @ 2.10GHz x 64
net_iface: auto
java: openjdk version "25.0.5" 2026-10-20
java_opts: -Xms1g -Xmx8g -XX:+UseParallelGC
params: cmd=true A=dahu-1.grenoble.grid5000.fr(172.18.20.1) B=dahu-11.grenoble.grid5000.fr(172.18.20.11) reps=100 warmup=10

## nfs
date: 2026-11-18T08:59:23+01:00
git_sha: none
git_modified_files: 0
site: grenoble.grid5000.fr
oar_job_id: 3172274
nodes: dahu-1.grenoble.grid5000.fr dahu-11.grenoble.grid5000.fr dahu-12.grenoble.grid5000.fr 
cpu: Intel(R) Xeon(R) Gold 6130 CPU @ 2.10GHz x 64
net_iface: auto
java: openjdk version "25.0.5" 2026-10-20
java_opts: -Xms1g -Xmx8g -XX:+UseParallelGC
params: A=dahu-1.grenoble.grid5000.fr B=dahu-11.grenoble.grid5000.fr sizes=1 1024 65536 1048576 16777216 67108864 reps=10

```
