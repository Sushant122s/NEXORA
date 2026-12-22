# Minimal Android adapter for the three functions used by ACF.
import os, shutil
from types import SimpleNamespace

def disk_usage(path): return shutil.disk_usage(path)
def pid_exists(pid):
    try: os.kill(int(pid),0); return True
    except PermissionError: return True
    except (OSError,ValueError): return False

def cpu_percent(interval=None): return None

def virtual_memory():
    from java import jclass
    ctx=jclass('com.acf.standalone.MainActivity').context
    info=jclass('android.app.ActivityManager$MemoryInfo')()
    ctx.getSystemService('activity').getMemoryInfo(info)
    total=int(info.totalMem); used=total-int(info.availMem)
    return SimpleNamespace(total=total,used=used,percent=100*used/total if total else 0)
