import os, sys, zipfile, shutil, subprocess, threading, secrets, sqlite3, pathlib
from werkzeug.serving import make_server

_server = None
MAX_ARCHIVE_ENTRIES = 2000
MAX_UNCOMPRESSED_BYTES = 250 * 1024 * 1024  # 250 MB safety cap

def _safe_extract_zip(zip_path, dest_dir, allowed_top_dirs=None):
    dest_path = pathlib.Path(dest_dir).resolve()
    total_uncompressed = 0
    with zipfile.ZipFile(zip_path, 'r') as z:
        entries = z.infolist()
        if len(entries) > MAX_ARCHIVE_ENTRIES:
            raise ValueError(f'Archive exceeds {MAX_ARCHIVE_ENTRIES} file limit')
        for info in entries:
            p = pathlib.PurePosixPath(info.filename)
            if p.is_absolute() or '..' in p.parts or not p.parts:
                raise ValueError('Invalid archive entry path')
            if allowed_top_dirs and p.parts[0] not in allowed_top_dirs:
                raise ValueError('Disallowed top-level directory in archive')
            if (info.external_attr >> 16) & 0o170000 == 0o120000:
                raise ValueError('Symlinks are prohibited in archive')
            total_uncompressed += info.file_size
            if total_uncompressed > MAX_UNCOMPRESSED_BYTES:
                raise ValueError('Uncompressed archive size exceeds 250 MB safety limit')
            target = (dest_path / pathlib.Path(*p.parts)).resolve()
            if not str(target).startswith(str(dest_path)):
                raise ValueError('Path traversal detected')
            if info.is_dir():
                target.mkdir(parents=True, exist_ok=True)
            else:
                target.parent.mkdir(parents=True, exist_ok=True)
                with z.open(info) as src, target.open('wb') as dst:
                    shutil.copyfileobj(src, dst)

def import_data(archive, files):
    root = pathlib.Path(files) / 'factory'
    if (root / 'data').exists():
        raise RuntimeError('Import allowed only before first startup; existing data preserved')
    free_bytes = shutil.disk_usage(files).free
    if free_bytes < 300 * 1024 * 1024:
        raise RuntimeError('Insufficient disk space (< 300 MB free) for archive import')
    stage = pathlib.Path(files) / 'import-stage'
    if stage.exists():
        shutil.rmtree(stage)
    stage.mkdir()
    try:
        _safe_extract_zip(archive, stage, allowed_top_dirs=('data', 'outputs', 'assets'))
        for name in ('factory.db', 'factory_dev.db'):
            db = stage / 'data' / name
            if not db.is_file():
                raise ValueError('Missing ' + name)
            with sqlite3.connect(db) as c:
                if c.execute('PRAGMA integrity_check').fetchone()[0] != 'ok':
                    raise ValueError('Database integrity failed')
                for (table,) in c.execute("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'").fetchall():
                    qt = '"' + table.replace('"', '""') + '"'
                    if table == 'sessions':
                        c.execute('DELETE FROM ' + qt)
                        continue
                    for col in c.execute('PRAGMA table_info(' + qt + ')').fetchall():
                        qc = '"' + col[1].replace('"', '""') + '"'
                        c.execute(
                            f'UPDATE {qt} SET {qc}=replace({qc}, ?, ?) WHERE typeof({qc})=\'text\' AND instr({qc},?)>0',
                            ('/root/ai-content-factory-dev', str(root), '/root/ai-content-factory-dev')
                        )
        for p in stage.rglob('*.json'):
            try:
                s = p.read_text()
                p.write_text(s.replace('/root/ai-content-factory-dev', str(root)))
            except UnicodeError:
                pass
        if root.exists():
            raise RuntimeError('Destination already exists')
        stage.rename(root)
    finally:
        if stage.exists():
            shutil.rmtree(stage)

def start(native, files, codezip, token):
    global _server
    if _server:
        return str(_server.server_port)
    root = pathlib.Path(files) / 'factory'
    root.mkdir(exist_ok=True)
    code = pathlib.Path(files) / 'code'
    code.mkdir(exist_ok=True)
    _safe_extract_zip(codezip, code)
    os.environ['AI_HUB_BASE_DIR'] = str(root)
    os.environ['ACF_ANDROID'] = '1'
    os.environ['ACF_NATIVE_DIR'] = native
    os.environ['FONTCONFIG_PATH'] = '/system/etc'
    os.chdir(root)
    sys.path.insert(0, str(code / 'app'))
    sys.path.insert(0, str(code / 'scripts'))
    original = subprocess.Popen
    class NativePopen(original):
        def __init__(self, args, *a, **kw):
            if isinstance(args, (list, tuple)) and args and str(args[0]) in ('ffmpeg', 'ffprobe'):
                args = list(args)
                args[0] = os.path.join(native, 'libacf_' + args[0] + '.so')
                env = dict(kw.get('env') or os.environ)
                env['LD_LIBRARY_PATH'] = native
                kw['env'] = env
            super().__init__(args, *a, **kw)
    subprocess.Popen = NativePopen
    import server
    from flask import request, abort
    @server.app.before_request
    def private_gate():
        if request.host != '127.0.0.1:' + str(_server.server_port) or not secrets.compare_digest(request.cookies.get('acf_native_gate', ''), token):
            abort(403)
    hooks = server.app.before_request_funcs[None]
    hooks.insert(0, hooks.pop())
    _server = make_server('127.0.0.1', 0, server.app, threaded=True)
    threading.Thread(target=_server.serve_forever, daemon=True).start()
    return str(_server.server_port)
