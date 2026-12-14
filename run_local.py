"""Launch the six JVMs on loopback. Ctrl+C stops this instance and preserves its database files."""
from pathlib import Path
import os
import shutil
import signal
import socket
import subprocess
import sys
import time
import urllib.error
import urllib.request

ROOT = Path(__file__).resolve().parent
PORTS = {"gateway": 8080, "user": 8101, "seat": 8102, "reservation": 8103,
         "statistics": 8104, "notification": 8105}


def main():
    java = os.getenv("CAMPUS_JAVA") or shutil.which("java")
    if not java:
        sys.exit("Install Java 17 and put java on PATH.")
    if not os.getenv("ADMIN_PASSWORD"):
        sys.exit("Set ADMIN_PASSWORD before starting (8..72 bytes).")
    state = Path(os.getenv("CAMPUS_STATE", ROOT / ".local")).resolve()
    (state / "logs").mkdir(parents=True, exist_ok=True)
    (state / "data").mkdir(exist_ok=True)
    base = int(os.getenv("PORT", "8080"))
    ports = {name: port - 8080 + base for name, port in PORTS.items()}
    jars = {}
    for name, port in ports.items():
        jar = ROOT / name / "target" / f"{name}-1.0.0.jar"
        jars[name] = jar if jar.exists() else ROOT / "lib" / f"{name}.jar"
        if not jars[name].is_file():
            sys.exit(f"Missing {name}.jar. Run mvn package first.")
        with socket.socket() as check:
            try:
                check.bind(("127.0.0.1", port))
            except OSError as error:
                sys.exit(f"Port {port} unavailable: {error}")
    env = os.environ.copy()
    env["DATA_DIR"] = (state / "data").as_posix()
    for name, port in ports.items():
        env["CLIENTS_" + name.upper()] = f"http://127.0.0.1:{port}"
    children, logs = {}, []
    signal.signal(signal.SIGTERM, lambda *_: sys.exit(0))
    try:
        for name, jar in jars.items():
            log = (state / "logs" / f"{name}.log").open("w", encoding="utf-8")
            logs.append(log)
            children[name] = subprocess.Popen(
                [java, "-Xmx160m", "-XX:ActiveProcessorCount=2", "-jar", str(jar),
                 "--server.address=127.0.0.1", f"--server.port={ports[name]}"],
                cwd=ROOT, env=env, stdout=log, stderr=subprocess.STDOUT)
        base_url = f"http://127.0.0.1:{base}"
        print("Starting services. Logs:", state / "logs", flush=True)
        limit = time.monotonic() + 180
        while True:
            for name, proc in children.items():
                if proc.poll() is not None:
                    sys.exit(f"{name} exited ({proc.returncode}). See {state / 'logs' / (name + '.log')}")
            if limit:
                ready = True
                for name, port in ports.items():
                    try:
                        with socket.create_connection(("127.0.0.1", port), timeout=.5):
                            pass
                    except OSError:
                        ready = False
                        break
                if ready:
                    print("Services listening. Gateway:", base_url, flush=True)
                    limit = None
                elif time.monotonic() >= limit:
                    sys.exit("Startup timeout. See logs.")
            time.sleep(1)
    except KeyboardInterrupt:
        pass
    finally:
        for proc in children.values():
            if proc.poll() is None:
                proc.terminate()
        for proc in children.values():
            try:
                proc.wait(timeout=10)
            except subprocess.TimeoutExpired:
                proc.kill()
                proc.wait()
        for log in logs:
            log.close()


if __name__ == "__main__":
    main()

