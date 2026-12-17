#!/usr/bin/env python3
"""Builds and runs the dev site on port 8080, apart from any terminal. Run with no arguments for usage."""
import argparse
import hashlib
import os
import signal
import socket
import subprocess
import sys
import time

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "../.."))
STATE = os.path.join(ROOT, "logs/devServer")
CLASSPATH = os.path.join(STATE, "classpath.txt")
STAMP = os.path.join(STATE, "running.txt")
SERVER_LOG = os.path.join(STATE, "server.log")
BUILD_LOG = os.path.join(STATE, "build.log")
MAIN = "streetlight.server.ApplicationKt"
PORT = 8080


def is_port_open():
    with socket.socket() as probe:
        probe.settimeout(0.5)
        return probe.connect_ex(("127.0.0.1", PORT)) == 0


def running():
    """The process id and classpath digest of the server this script started, or `None` when it is not running."""
    if not os.path.isfile(STAMP):
        return None
    pid, digest = open(STAMP).read().split()
    try:
        args = open(f"/proc/{pid}/cmdline", "rb").read().decode().split("\0")
    except OSError:
        return None
    return (int(pid), digest) if MAIN in args else None


def digest():
    """A digest of what the server runs on: its classpath, and the time and size of each file outside the Gradle cache."""
    classpath = open(CLASSPATH).read()
    total = hashlib.sha256(classpath.encode())
    for entry in classpath.split(os.pathsep):
        if "/.gradle/" in entry:
            continue
        files = [entry] if os.path.isfile(entry) else [os.path.join(at, name) for at, _, names in os.walk(entry) for name in names]
        for file in sorted(files):
            stat = os.stat(file)
            total.update(f"{file} {stat.st_mtime_ns} {stat.st_size}\n".encode())
    return total.hexdigest()


def build(with_koala):
    tasks = [":web:jsBrowserDevelopmentWebpack", ":server:devClasspath"]
    if with_koala:
        tasks.append(":koala:jsBrowserProductionWebpack")
    init = os.path.join(ROOT, "tools/bonvoya/classpath.init.gradle")
    command = ["./gradlew", "--console=plain", "-I", init, f"-PclasspathFile={CLASSPATH}", *tasks]
    start = time.time()
    with open(BUILD_LOG, "w") as log:
        result = subprocess.run(command, cwd=ROOT, stdout=log, stderr=subprocess.STDOUT)
    lines = open(BUILD_LOG, errors="replace").read().splitlines()
    if result.returncode != 0:
        errors = [it for it in lines if it.startswith("e: ") or "ERROR in" in it]
        print("\n".join(errors[:40] or lines[-40:]))
        sys.exit(f"build failed in {time.time() - start:.0f}s; the server was left as it was. Full log: {BUILD_LOG}")
    print(f"built in {time.time() - start:.0f}s")


def stop(args=None):
    server = running()
    if not server:
        print("not running")
        return
    os.kill(server[0], signal.SIGTERM)
    for _ in range(100):
        if not running():
            break
        time.sleep(0.1)
    else:
        os.kill(server[0], signal.SIGKILL)
    os.remove(STAMP)
    print("stopped")


def start(current):
    if is_port_open():
        sys.exit(f"port {PORT} is held by a server this script did not start; ask for it to be stopped")
    java = os.path.join(os.environ["JAVA_HOME"], "bin/java") if "JAVA_HOME" in os.environ else "java"
    with open(SERVER_LOG, "w") as log:
        process = subprocess.Popen(
            [java, "-Dfile.encoding=UTF-8", "-cp", open(CLASSPATH).read(), MAIN],
            cwd=os.path.join(ROOT, "server"), stdin=subprocess.DEVNULL, stdout=log, stderr=subprocess.STDOUT, start_new_session=True,
        )
    with open(STAMP, "w") as stamp:
        stamp.write(f"{process.pid} {current}")
    begun = time.time()
    while not is_port_open():
        if process.poll() is not None or time.time() - begun > 60:
            print("".join(open(SERVER_LOG, errors="replace").readlines()[-30:]))
            sys.exit(f"the server did not come up. Full log: {SERVER_LOG}")
        time.sleep(0.3)
    print(f"server up in {time.time() - begun:.0f}s at http://localhost:{PORT}/")


def refresh(args):
    os.makedirs(STATE, exist_ok=True)
    build(args.koala)
    current = digest()
    server = running()
    if server and server[1] == current:
        print("the server is unchanged; reload the page for the new web build")
        return
    if server:
        stop()
    start(current)


def status(args):
    server = running()
    print(f"running as {server[0]}" if server else "not running", "with the port open" if is_port_open() else "with the port closed")


def log(args):
    lines = open(BUILD_LOG if args.build else SERVER_LOG, errors="replace").readlines()
    if args.find:
        lines = [it for it in lines if args.find.lower() in it.lower()]
    print("".join(lines[-args.lines:]), end="")


def main():
    parser = argparse.ArgumentParser(description="Builds and runs the dev site on port 8080, apart from any terminal.")
    commands = parser.add_subparsers(required=True)

    def command(name, run, help):
        sub = commands.add_parser(name, help=help)
        sub.set_defaults(run=run)
        return sub

    sub = command("refresh", refresh, "build the web and the server, and restart the server when its code changed")
    sub.add_argument("--koala", action="store_true", help="also build koala.js, which holds the handlers written in markup")
    command("stop", stop, "stop the server")
    command("status", status, "whether the server runs")
    sub = command("log", log, "the last lines of the server's output")
    sub.add_argument("lines", nargs="?", type=int, default=40)
    sub.add_argument("--find", help="only lines that hold this text")
    sub.add_argument("--build", action="store_true", help="read the last build's output instead")
    args = parser.parse_args()
    args.run(args)


if __name__ == "__main__":
    main()
