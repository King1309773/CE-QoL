"""Generate test-only comparisons against CE QoL 1.6.2. Never patch the shipped mod."""
from pathlib import Path
import sys

dest=Path(sys.argv[1])
src=Path(__file__).resolve().parents[2]/'src/main/java/dev/rlcraftceaddons/ceqol/client'
mob=(src/'tools/MobHighlights.java').read_text(encoding='utf-8')
def replace(s,old,new):
    assert s.count(old)==1, old
    return s.replace(old,new)
def emit(name,body):
    (dest/(name+'.java')).write_text(body.replace('class MobHighlights','class '+name),encoding='utf-8')

import subprocess
def previous(name):
    return subprocess.check_output(["git","show","v1.6.2:src/main/java/dev/rlcraftceaddons/ceqol/client/"+name+".java"],
                                   cwd=src,encoding='utf8')
emit("PreviousMobs",previous("tools/MobHighlights"))
(dest/"PreviousButton.java").write_text(previous("ConfigButton").replace("ConfigButton","PreviousButton"),encoding="utf8")
# Compare selection cost alone against a full sort with the same lazy text and rendering code.
full=replace(mob,"            closest.offer(mark, keep);","")
full=replace(full,"        blights.clear();","""        blights.clear();
        marks.sort(Comparator.comparingDouble(m -> m.distance));""")
emit("SortedMobs",full)
menu=(src/'CategoryScreen.java').read_text(encoding='utf-8').replace('CategoryScreen','ProfileCategoryScreen')
menu=replace(menu,'    private void drawRow(', '    public boolean skipButtons, skipRows;\n    private void drawRow(')
menu=replace(menu,'        String state=rowStates.get(e);','        if(skipRows)return;\n        String state=rowStates.get(e);')
menu=replace(menu,'        super.drawScreen(x,y,ticks);\n        for (GuiButton','        if(skipButtons)return;\n        super.drawScreen(x,y,ticks);\n        for (GuiButton')
(dest/'ProfileCategoryScreen.java').write_text(menu,encoding='utf-8')
(dest/"PreviousMenu.java").write_text(menu.replace("ProfileCategoryScreen","PreviousMenu")
    .replace("ConfigButton","PreviousButton"),encoding="utf8")
