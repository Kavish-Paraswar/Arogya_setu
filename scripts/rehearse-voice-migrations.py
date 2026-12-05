"""Read-only source dump; migrations run solely on a fresh isolated localhost:13307 clone.
No credentials or patient content are printed. Dump/report stay in ignored local folders.
"""
import datetime
import json
import os
import re
import subprocess
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
BIN=Path(r"C:\Program Files\MySQL\MySQL Server 8.0\bin")


def main():
    props=(ROOT/"backend-springboot/src/main/resources/application.properties").read_text(encoding="utf-8")
    host=os.getenv("DB_HOST","localhost");port=os.getenv("DB_PORT","3306");name=os.getenv("DB_NAME","arogya_rural")
    if os.getenv("DATABASE_URL") or host not in {"localhost","127.0.0.1"} or port!="3306" or name!="arogya_rural":
        raise SystemExit("Source override detected; review the source explicitly before rehearsal.")
    user=os.getenv("DB_USERNAME",os.getenv("DB_USER","root"))
    default=re.search(r"spring.datasource.password=\$\{DB_PASSWORD:([^}]*)\}",props)
    password=os.getenv("DB_PASSWORD", default[1] if default else "")
    env={**os.environ,"MYSQL_PWD":password}
    source=["--protocol=TCP","--host=127.0.0.1","--port=3306",f"--user={user}"]
    target=["--protocol=TCP","--host=127.0.0.1","--port=13307","--user=root"]
    target_env={**os.environ,"MYSQL_PWD":""}
    def sql(args,query,environment):
        result=subprocess.run([str(BIN/"mysql.exe"),*args,"--batch","--skip-column-names","-e",query],env=environment,capture_output=True,text=True)
        if result.returncode:
            code=re.search(r"ERROR (\d+)",result.stderr)
            endpoint="source 3306" if "--port=3306" in args else "isolated 13307"
            raise RuntimeError(f"Database access failed for {endpoint}; MySQL error {code[1] if code else 'unknown'} (details withheld).")
        return result.stdout.strip()
    actual=sql(target,"SELECT @@datadir",target_env)
    if Path(actual).resolve()!=(ROOT/".local-runtime/voice-mysql").resolve():raise RuntimeError("Unexpected isolated datadir")
    tables=sql(source+[name],"SHOW TABLES",env).splitlines()
    if not tables:raise RuntimeError("Source database contains no tables")
    if any(not re.fullmatch(r"[A-Za-z0-9_]+",t) for t in tables):raise RuntimeError("Unusual table identifier requires review")
    if any(t.startswith("voice_") for t in tables):raise RuntimeError("Source already contains voice tables; migration baseline requires explicit review")
    counts={t:int(sql(source+[name],f"SELECT COUNT(*) FROM `{t}`",env)) for t in tables}
    stamp=datetime.datetime.now(datetime.timezone.utc).strftime("%Y%m%d_%H%M%S")
    backup=ROOT/".local-backups"/f"voice-source-{stamp}.sql";backup.parent.mkdir(exist_ok=True)
    with backup.open("wb") as output:
        result=subprocess.run([str(BIN/"mysqldump.exe"),*source,"--single-transaction","--skip-lock-tables","--skip-triggers","--set-gtid-purged=OFF",name],env=env,stdout=output,stderr=subprocess.PIPE)
    if result.returncode:raise RuntimeError("Read-only dump failed; no migration was attempted")
    clone="voice_agent_rehearsal_"+stamp
    sql(target,f"CREATE DATABASE `{clone}`",target_env)
    with backup.open("rb") as data:
        result=subprocess.run([str(BIN/"mysql.exe"),*target,clone],env=target_env,stdin=data,stdout=subprocess.DEVNULL,stderr=subprocess.PIPE)
    if result.returncode:raise RuntimeError("Clone import failed; no working database was modified")
    before={t:int(sql(target+[clone],f"SELECT COUNT(*) FROM `{t}`",target_env)) for t in tables}
    if before!=counts:raise RuntimeError("Source changed during export; repeat with a quiescent source")
    for migration in ["003_voice_communication.sql","004_voice_conversations.sql","005_voice_notification_dedup.sql","006_voice_response_metrics.sql"]:
        with (ROOT/"backend-springboot/migrations"/migration).open("rb") as script:
            result=subprocess.run([str(BIN/"mysql.exe"),*target,clone],env=target_env,stdin=script,stdout=subprocess.DEVNULL,stderr=subprocess.PIPE)
        if result.returncode:raise RuntimeError(f"Clone-only migration failed: {migration}; inspect clone, not source")
    after={t:int(sql(target+[clone],f"SELECT COUNT(*) FROM `{t}`",target_env)) for t in tables}
    assert before==after,"Existing row counts changed"
    report={"source":"local:3306/arogya_rural","clone":clone,"source_read_only":True,"source_tables":len(tables),"source_rows":sum(counts.values()),"existing_row_counts_preserved":True,"migrations":[3,4,5,6],"backup":str(backup.relative_to(ROOT)),"triggers_excluded":True}
    (ROOT/".local-runtime/voice-populated-rehearsal.json").write_text(json.dumps(report,indent=2),encoding="utf-8")
    print(json.dumps(report))


if __name__=="__main__":
    try:main()
    except (RuntimeError,AssertionError) as error:raise SystemExit(str(error)) from None
