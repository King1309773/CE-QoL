"""Validate profiles and summarize per-window metrics without combining different sessions."""
import csv
from collections import defaultdict
from pathlib import Path
from statistics import median
import re
import sys
from math import ceil

def q(data, frac):
    return sorted(data)[ceil(len(data) * frac) - 1]

def frames(root):
    frames = defaultdict(list)
    with (root/"frames.csv").open() as stream:
        for row in csv.DictReader(stream):
            frames[int(row["round"]),row["mode"]].append(tuple(int(row[k]) for k in
                            ["ms_epoch","interval_ns","cpu_wall_ns","gpu_span_ns"]))
    counters=[]
    if (root/"engine.csv").is_file():
        with (root/"engine.csv").open() as stream:
            counters=[(int(x["ms_end"]),float(x["percent"])) for x in csv.DictReader(stream)]
    def calc(rows):
        ms,dt,submit,span = zip(*rows)
        load=[v for t,v in counters if ms[0]+1050 <= t <= ms[-1]]
        if not 7500<ms[-1]-ms[0]<8200 or len(dt)<50:
            raise ValueError("short or interrupted sampling window")
        return [len(dt)*1e9/sum(dt),median(dt)/1e6,q(dt,.95)/1e6,q(dt,.99)/1e6,
                sum(t>33333333 for t in dt),median(submit)/1e6,median(span)/1e6,
                median(load) if load else float("nan"),len(load)]
    modes="off chests boxes glow both all".split()
    if (1,"balanced") in frames:
        modes+=["balanced","unfiltered","radius"]
    assert len(frames)==len(modes)*5
    data={k:calc(v) for k,v in frames.items()}
    complete=[r for r in range(1,6) if all(data[r,m][8]>=5 for m in modes)]
    print("3D paired rounds",complete)
    print("mode samples FPS median_ms p95 p99 slow_total submit_ms GPU_span_ms 3D_busy_pct 3D_samples")
    with (root/"windows.csv").open("w",newline="") as out:
        writer=csv.writer(out)
        writer.writerow("round mode FPS median_ms p95 p99 slow submit_ms GPU_span_ms 3D_busy_pct 3D_samples".split())
        for key in sorted(data):
            writer.writerow([*key,*data[key]])
    for m in modes:
        cols=list(zip(*(data[r,m] for r in range(1,6))))
        cols[7]=[data[r,m][7] for r in complete] or [float("nan")]
        cols[8]=[data[r,m][8] for r in complete]
        print(m,sum(len(frames[r,m]) for r in range(1,6)),
              *(sum(col) if i in (4,8) else round(median(col),3) for i,col in enumerate(cols)))
    comparisons=[('off','chests'),('off','boxes'),('off','glow'),('boxes','both'),('both','all'),('off','all')]
    if 'balanced' in modes:
        comparisons += [('unfiltered','all'),('unfiltered','balanced'),('all','balanced')]
    for a,b in comparisons:
        print(a,'->',b,'change / higher rounds for dt,p95,span,busy:')
        for k in (1,2,6,7):
            diffs=[data[r,b][k]-data[r,a][k] for r in (complete if k==7 else range(1,6))]
            if not diffs:
                print("n/a",end="  ")
                continue
            print("%.3f (%d)"%(median(diffs),sum(d>0 for d in diffs)),end="  ")
        print()

def parts(text):
    assert "PROFILE_PARTS_PASS" in text
    samples=defaultdict(list)
    for name,mid,tail in re.findall(r"SCAN_US (\w+) median=([\d.]+) p95=([\d.]+)",text):
        samples[name].append((float(mid),float(tail)))
    paired="paired_previous" in samples
    assert len(samples)==(13 if paired else 11 if "menu_previous" in samples else 10)
    assert all(len(v)==(12 if k.startswith('paired_') else 6) for k,v in samples.items())
    for key,rows in sorted(samples.items()):
        mid,tail=map(median,zip(*rows))
        base=key.split('_')[0]
        ref=samples[base+('_full' if base in ('menu','paired') else '_stock')]
        change=(mid/median(x[0] for x in ref)-1)*100
        print(f"{key} {mid:.2f} us p95={tail:.2f} change={change:+.1f}% faster={sum(x[0]<y[0] for x,y in zip(rows,ref))}/{len(rows)}")

def memory(text):
    # Early fixtures used printf, and a finalizer warning may interrupt the line.
    text=re.sub(r"\[\d\d:\d\d:\d\d\] \[Finalizer/WARN\] \[LoliASM\]: Clearing LoliStringPool \d+\n", "", text)
    rows=[dict(re.findall(r"(\w+)=([\w-]+)",line)) for line in text.splitlines() if 'PROFILE_MEM sec=' in line]
    assert len(rows)==(72 if "soak=true" in text else 24)
    for i,row in enumerate(rows):
        active=i%6<5 and 'control=true' not in text
        assert row['dim']==['0','-1','0','-1','0','menu'][i%6]
        assert int(row["session"])==1+i//6 and int(row['gc'])>0 and row['stale']=='0'
        assert all(int(row[k])==(32 if active else 0) for k in ['marks','glow','seen','boxes'])
        assert int(row["spawners"])==int(active)
        if row["dim"]=="menu":
            print(row)
    return rows

def heap_counts(root, session):
    values = defaultdict(lambda: [0, 0])
    for line in (root/f"histogram-{session}.txt").read_text(encoding="utf8", errors="replace").splitlines():
        fields = line.split()
        if len(fields) < 4 or not fields[0].endswith(":"):
            continue
        name = fields[3].split("/0x")[0]
        values[name][0] += int(fields[1])
        values[name][1] += int(fields[2])
    return values

def print_growth(root, sessions):
    import operator
    samples = [heap_counts(root, n) for n in sessions]
    counts = []
    for cls in set().union(*samples):
        n, size = zip(*(sample[cls] for sample in samples))
        counts.append((size[-1]-size[0], cls, *n, *size))
    counts.sort(reverse=True, key=operator.itemgetter(0))
    with (root/"growth.csv").open("w", encoding="utf8", newline="") as stream:
        writer=csv.writer(stream)
        writer.writerow(["delta","class"]+[f"count{k}" for k in sessions]+[f"bytes{k}" for k in sessions])
        writer.writerows(counts)
    for row in counts[:10]:
        print(*row)
    mods=[row for row in counts if "rlcraftceaddons." in row[1] or "northwestwind.forgeautofish" in row[1]]
    print("CE QoL package shallow byte change",sum(row[0] for row in mods))
    for row in mods[:3]:
        print(*row)

def print_memory_summary(root, text):
    rows=memory(text)
    sessions=[k for k in (1,6,12) if (root/f"histogram-{k}.txt").is_file()]
    if len(sessions)>1:
        print_growth(root,sessions)
    with (root/"memory.csv").open("w", newline="") as out:
        writer=csv.DictWriter(out,fieldnames=list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)
    print("total monitored seconds",int(rows[-1]['sec'])-int(rows[0]['sec']))
    print("heap min/max MiB, peak retained worlds",min(int(r['heap']) for r in rows),
          max(int(r['heap']) for r in rows),max(int(r['alive']) for r in rows))

if __name__=="__main__":
    for arg in sys.argv[1:]:
        root=Path(arg)
        log=(root/'stdout.log').read_text(encoding='utf-8',errors='replace')
        assert 'DROPS_SMOKE_COMPLETE' in log and 'DROPS_SMOKE_PROFILE_PASS' in log
        if 'PROFILE_MEM sec=' in log:
            print_memory_summary(root,log)
        elif 'PROFILE_FOCUS_PASS' in log:
            assert all(marker in log for marker in ['CE_COMPAT_PASS', 'PROFILE_TYPES_PASS', 'PROFILE_PIN_PASS'])
            print(*[line for line in log.splitlines() if 'PROFILE_FOCUS' in line or 'PROFILE_PIN_PASS' in line],sep='\n')
        elif 'PROFILE_PARTS_PASS' in log:
            parts(log)
        else:
            frames(root)
