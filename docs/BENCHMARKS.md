# Benchmarks

Measured on 25 December 2026 with Minecraft 26.4.1, Fabric, vanilla renderer, 1920 x 1080, render distance 8, a flat world, Intel i9-14900K and
RTX 4080 SUPER. Each value is the mean of two runs of about five seconds. Runs differ by about 0.02 ms from one to the next, so smaller differences mean nothing.
Run them again with `./gradlew :fabric:runClientGameTest -Ploader=fabric -Pscenario=bench` (or `waypoint-bench`).

## Mark renderer

"First" is the original renderer, "second" the first improvement, "now" the redesign. Median frame time in ms, quads drawn, vertex memory.

| Scene | First | Second | Now | Quads first | Quads second | Quads now | Memory first | Memory now |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 0 nothing | 0.231 | 0.221 | 0.221 | 0 | 0 | 0 | 0 KiB | 0 KiB |
| 1 single | 0.231 | 0.219 | 0.215 | 222 | 77 | 25 | 14 KiB | 3 KiB |
| 100 independent | 0.229 | 0.220 | 0.220 | 22,200 | 7,572 | 2,380 | 1,388 KiB | 260 KiB |
| 1000 independent | 0.269 | 0.236 | 0.231 | 222,000 | 70,899 | 19,706 | 13,875 KiB | 2,155 KiB |
| 10000 scattered | 0.328 | 0.248 | 0.262 | 796,218 | 253,270 | 111,758 | 49,764 KiB | 12,224 KiB |
| 10000 connected | 0.346 | 0.234 | 0.235 | 434,160 | 20,860 | 92 | 27,135 KiB | 10 KiB |
| 8000 irregular connected | 0.273 | 0.226 | 0.235 | 271,632 | 36,478 | 15,744 | 16,977 KiB | 1,722 KiB |
| 100000 stored | 0.235 | 0.225 | 0.229 | 23,802 | 8,371 | 4,602 | 1,488 KiB | 503 KiB |
| 2500 dense symbols | 0.236 | 0.236 | 0.234 | 80,315 | 80,315 | 2,500 | 5,020 KiB | 273 KiB |
| 0 nothing again | 0.217 | 0.218 | 0.222 | 0 | 0 | 0 | 0 KiB | 0 KiB |

99th percentile (ms) and 1 % low (fps):

| Scene | First | Second | Now |
| --- | ---: | ---: | ---: |
| 0 nothing | 1.30 / 597 | 1.22 / 630 | 1.22 / 660 |
| 1 single | 1.23 / 666 | 1.20 / 679 | 1.19 / 684 |
| 100 independent | 1.21 / 680 | 1.21 / 658 | 1.20 / 668 |
| 1000 independent | 1.35 / 602 | 1.24 / 658 | 1.23 / 666 |
| 10000 scattered | 1.45 / 563 | 1.26 / 656 | 1.26 / 649 |
| 10000 connected | 1.53 / 530 | 1.21 / 678 | 1.20 / 658 |
| 8000 irregular connected | 1.32 / 583 | 1.18 / 708 | 1.24 / 634 |
| 100000 stored | 1.21 / 662 | 1.16 / 677 | 1.21 / 666 |
| 2500 dense symbols | 1.25 / 668 | 1.25 / 648 | 1.25 / 668 |
| 0 nothing again | 1.23 / 659 | 1.23 / 672 | 1.22 / 678 |

## Waypoints

A generated world. Up to 100 waypoints lie within 200 blocks, more lie within 2,000. One run each. "Layout" is the CPU time Chalkline
spends on choosing and placing labels.

| Saved | Labels shown | Median | 99th pct | 1 % low | Layout |
| ---: | ---: | ---: | ---: | ---: | ---: |
| 0 | 0 | 0.395 ms | 1.46 ms | 549 fps | 0.0003 ms |
| 10 | 3 | 0.389 ms | 1.46 ms | 544 fps | 0.0022 ms |
| 100 | 20 | 0.419 ms | 1.49 ms | 552 fps | 0.0097 ms |
| 1,000 | 9 | 0.404 ms | 1.46 ms | 539 fps | 0.0046 ms |
| 10,000 | 24 | 0.400 ms | 1.40 ms | 559 fps | 0.0281 ms |
| 0 | 0 | 0.375 ms | 1.44 ms | 570 fps | 0.0006 ms |

The two rows with 0 waypoints differ by 0.02 ms, which is as much as the difference to the rows with labels.

## Not measured

- Sodium, Iris and shader packs
- NeoForge frame times
- Load and save time of very large files
- Any other graphics card, and any Minecraft version other than 26.4.1
