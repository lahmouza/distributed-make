#!/usr/bin/env python3
"""Analyse des performances brutes (livrable séance 3).

usage : python3 analysis/analyse_raw.py results/<dossier>

Lit les CSV produits par les scripts de mesure du dossier :
  pingpong.csv  (mode,src,dst,size,chunk,rep,rtt_ns)       bench_pingpong.sh mem|file
  launcher.csv  (mode,host,cmd,rep,total_ns,exec_ns)       bench_launcher.sh
  nfs.csv       (op,size,rep,ns)                           bench_nfs.sh (facultatif)
et produit dans le même dossier :
  summary.md               tableau résumé + paramètres du modèle + métadonnées
  summary_pingpong.csv     statistiques par (mode, taille)
  fig_pingpong_time.png    T(N) : tous les points + médiane + modèle affine
  fig_pingpong_bw.png      débit apparent N / (T(N) - RTT)
  fig_launcher.png         distribution du coût de lancement local / distant
  fig_nfs.png              (si nfs.csv)

Modèle affine (planning du cours) : T(N) = RTT + N / B
  RTT = T(1) (≈ 2 x latence) ; débit(N) = N / (T(N) - RTT)
On ajuste aussi a + b N par moindres carrés sur les médianes (a = RTT, B = 1/b).

Dépendances : pandas, matplotlib (pip install --user pandas matplotlib).
"""
import math
import sys
from pathlib import Path

import pandas as pd
import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402

# quantiles de Student à 97,5 % (IC à 95 %), ddl 1..30 ; au-delà ~1,96
T975 = [12.706, 4.303, 3.182, 2.776, 2.571, 2.447, 2.365, 2.306, 2.262, 2.228, 2.201, 2.179, 2.160,
        2.145, 2.131, 2.120, 2.110, 2.101, 2.093, 2.086, 2.080, 2.074, 2.069, 2.064, 2.060, 2.056,
        2.052, 2.048, 2.045, 2.042]

COLORS = {"mem": "#1f77b4", "file": "#d62728", "local": "#2ca02c", "remote": "#9467bd",
          "write": "#ff7f0e", "read": "#17becf"}


def stats(series):
    """n, moyenne, IC95 (demi-largeur), médiane, min, max."""
    s = series.dropna()
    n = len(s)
    mean = s.mean()
    sd = s.std(ddof=1) if n > 1 else 0.0
    t = T975[n - 2] if 2 <= n <= 31 else 1.96
    ci = t * sd / math.sqrt(n) if n > 1 else float("nan")
    return pd.Series({"n": n, "mean": mean, "ci95": ci, "median": s.median(), "min": s.min(), "max": s.max()})


def human_size(n):
    for unit in ["o", "Kio", "Mio", "Gio"]:
        if n < 1024 or unit == "Gio":
            return f"{n:.0f} {unit}" if unit == "o" else f"{n:.3g} {unit}"
        n /= 1024


def fit_affine(sizes, times):
    """Moindres carrés T = a + b N ; renvoie (a, b)."""
    n = len(sizes)
    mx = sum(sizes) / n
    my = sum(times) / n
    sxx = sum((x - mx) ** 2 for x in sizes)
    sxy = sum((x - mx) * (y - my) for x, y in zip(sizes, times))
    b = sxy / sxx if sxx > 0 else float("nan")
    return my - b * mx, b


def md_table(df, floatfmt="{:.4g}"):
    cols = list(df.columns)
    lines = ["| " + " | ".join(cols) + " |", "|" + "---|" * len(cols)]
    for _, row in df.iterrows():
        cells = []
        for c in cols:
            v = row[c]
            cells.append(floatfmt.format(v) if isinstance(v, float) else str(v))
        lines.append("| " + " | ".join(cells) + " |")
    return "\n".join(lines)


def analyse_pingpong(d, out):
    f = d / "pingpong.csv"
    if not f.exists():
        return
    df = pd.read_csv(f)
    df["t_us"] = df["rtt_ns"] / 1e3
    summ = (df.groupby(["mode", "size"])["t_us"].apply(stats).unstack().reset_index())
    model_lines = []
    fig, ax = plt.subplots(figsize=(7, 4.5))
    fig2, ax2 = plt.subplots(figsize=(7, 4.5))
    for mode, g in df.groupby("mode"):
        c = COLORS.get(mode, None)
        sm = summ[summ["mode"] == mode].sort_values("size")
        rtt_us = float(sm[sm["size"] == sm["size"].min()]["median"].iloc[0])
        a, b = fit_affine(list(sm["size"]), list(sm["median"]))
        bw_fit = 1 / b if b > 0 else float("nan")  # octets / µs = Mo/s
        summ.loc[summ["mode"] == mode, "debit_MBps"] = [
            (s / (m - rtt_us)) if (s > 1 and m > rtt_us) else float("nan")
            for s, m in zip(sm["size"], sm["median"])]
        model_lines.append(
            f"- **{mode}** : RTT = T({int(sm['size'].min())} o) = **{rtt_us:.1f} µs** "
            f"(latence ≈ RTT/2 = {rtt_us / 2:.1f} µs) ; ajustement affine T(N) = {a:.1f} µs + N / B "
            f"avec **B = {bw_fit:.0f} Mo/s ({bw_fit * 8 / 1000:.2f} Gbit/s)** ; débit apparent max "
            f"{summ[summ['mode'] == mode]['debit_MBps'].max():.0f} Mo/s")
        ax.scatter(g["size"], g["t_us"], s=6, alpha=0.25, color=c)
        ax.plot(sm["size"], sm["median"], "-o", ms=3, color=c, label=f"{mode} : médiane ({int(sm['n'].iloc[0])} mesures/taille)")
        xs = sorted(sm["size"])
        ax.plot(xs, [a + b * x for x in xs], "--", lw=1, color=c, label=f"{mode} : modèle {a:.0f} µs + N/{bw_fit:.0f} Mo/s")
        ss = summ[(summ["mode"] == mode) & (summ["size"] > 1)]
        ax2.plot(ss["size"], ss["debit_MBps"], "-o", ms=3, color=c, label=mode)
    ax.set_xscale("log", base=2)
    ax.set_yscale("log")
    ax.set_xlabel("taille du message N (octets)")
    ax.set_ylabel("aller-retour T(N) (µs)")
    ax.set_title("Ping-pong Pekko/Artery TCP entre deux noeuds")
    ax.grid(True, which="both", alpha=0.3)
    ax.legend(fontsize=8)
    fig.tight_layout()
    fig.savefig(out / "fig_pingpong_time.png", dpi=150)
    ax2.set_xscale("log", base=2)
    ax2.set_xlabel("taille du message N (octets)")
    ax2.set_ylabel("débit N / (T(N) - RTT) (Mo/s)")
    ax2.set_title("Débit apparent en fonction de la taille")
    ax2.grid(True, which="both", alpha=0.3)
    ax2.legend()
    fig2.tight_layout()
    fig2.savefig(out / "fig_pingpong_bw.png", dpi=150)
    plt.close("all")
    summ.to_csv(out / "summary_pingpong.csv", index=False)
    tab = summ.copy()
    tab["taille"] = tab["size"].map(human_size)
    tab["n"] = tab["n"].astype(int)
    tab = tab[["mode", "taille", "n", "median", "mean", "ci95", "min", "max", "debit_MBps"]]
    tab.columns = ["mode", "taille", "n", "médiane (µs)", "moyenne (µs)", "IC95 ± (µs)", "min (µs)", "max (µs)",
                   "débit (Mo/s)"]
    return ("## Ping-pong (latence / débit)\n\n" + "\n".join(model_lines) + "\n\n"
            + "![T(N)](fig_pingpong_time.png)\n![débit](fig_pingpong_bw.png)\n\n" + md_table(tab) + "\n")


def analyse_launcher(d, out):
    f = d / "launcher.csv"
    if not f.exists():
        return
    df = pd.read_csv(f, dtype={"cmd": str})  # sinon pandas lit "true" comme un booléen
    df["total_ms"] = df["total_ns"] / 1e6
    df["exec_ms"] = df["exec_ns"] / 1e6
    df["overhead_ms"] = df["total_ms"] - df["exec_ms"]
    rows = []
    for (mode, cmd), g in df.groupby(["mode", "cmd"]):
        for col, label in [("total_ms", "total vu du maître"), ("exec_ms", "fork+exec+wait sur le worker"),
                           ("overhead_ms", "surcoût intergiciel")]:
            if mode == "local" and col != "total_ms":
                continue
            st = stats(g[col])
            rows.append({"mode": mode, "cmd": cmd, "mesure": label, "n": int(st["n"]), "médiane (ms)": st["median"],
                         "moyenne (ms)": st["mean"], "IC95 ± (ms)": st["ci95"], "min (ms)": st["min"],
                         "max (ms)": st["max"]})
    tab = pd.DataFrame(rows)
    fig, ax = plt.subplots(figsize=(6, 4))
    groups = [(m, g["total_ms"]) for m, g in df.groupby("mode")]
    ax.boxplot([g for _, g in groups], showfliers=True)
    ax.set_xticks(range(1, len(groups) + 1), [m for m, _ in groups])
    for i, (m, g) in enumerate(groups, start=1):
        ax.scatter([i + (k % 7 - 3) * 0.02 for k in range(len(g))], g, s=5, alpha=0.4, color=COLORS.get(m))
    ax.set_ylabel("temps de lancement (ms)")
    ax.set_title(f"Lanceur de processus : '{df['cmd'].iloc[0]}'")
    ax.grid(True, axis="y", alpha=0.3)
    fig.tight_layout()
    fig.savefig(out / "fig_launcher.png", dpi=150)
    plt.close(fig)
    return "## Lanceur de processus\n\n![lanceur](fig_launcher.png)\n\n" + md_table(tab) + "\n"


def analyse_nfs(d, out):
    f = d / "nfs.csv"
    if not f.exists():
        return
    df = pd.read_csv(f)
    df["t_ms"] = df["ns"] / 1e6
    summ = df.groupby(["op", "size"])["t_ms"].apply(stats).unstack().reset_index()
    summ["debit_MBps"] = [s / (m * 1e3) if s > 1 else float("nan") for s, m in zip(summ["size"], summ["median"])]
    fig, ax = plt.subplots(figsize=(6, 4))
    for op, g in summ.groupby("op"):
        ax.plot(g["size"], g["median"], "-o", ms=3, label=op, color=COLORS.get(op))
    ax.set_xscale("log", base=2)
    ax.set_yscale("log")
    ax.set_xlabel("taille du fichier (octets)")
    ax.set_ylabel("temps médian (ms)")
    ax.set_title("NFS (home G5K)")
    ax.grid(True, which="both", alpha=0.3)
    ax.legend()
    fig.tight_layout()
    fig.savefig(out / "fig_nfs.png", dpi=150)
    plt.close(fig)
    tab = summ.copy()
    tab["taille"] = tab["size"].map(human_size)
    tab["n"] = tab["n"].astype(int)
    tab = tab[["op", "taille", "n", "median", "ci95", "min", "max", "debit_MBps"]]
    tab.columns = ["op", "taille", "n", "médiane (ms)", "IC95 ± (ms)", "min (ms)", "max (ms)", "débit (Mo/s)"]
    return "## NFS\n\n![nfs](fig_nfs.png)\n\n" + md_table(tab) + "\n"


def main():
    if len(sys.argv) != 2:
        print(__doc__)
        sys.exit(1)
    d = Path(sys.argv[1])
    parts = ["# Performances brutes — Pekko (Artery TCP) sur Grid'5000\n",
             "Généré automatiquement par `analysis/analyse_raw.py `.\n"]
    for fn in (analyse_pingpong, analyse_launcher, analyse_nfs):
        r = fn(d, d)
        if r:
            parts.append(r)
    meta = d / "metadata.txt"
    if meta.exists():
        parts.append("## Paramètres des mesures (metadata.txt)\n\n```\n" + meta.read_text() + "```\n")
    (d / "summary.md").write_text("\n".join(parts), encoding="utf-8")
    print(f"écrit : {d / 'summary.md'}")


if __name__ == "__main__":
    main()
