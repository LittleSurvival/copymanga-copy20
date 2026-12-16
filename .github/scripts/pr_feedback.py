"""Render actionable failures in GitHub Checks and the job summary."""

import html
import os
import re
import subprocess
import sys
from pathlib import Path
from typing import NamedTuple


class Problem(NamedTuple):
    path: str
    reason: str
    fix: str
    line: int = 0


def escape(value: str) -> str:
    return value.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


def report(title: str, problems: list[Problem]) -> int:
    if not problems:
        return 0
    problems = list(dict.fromkeys(problems))
    rows = [f"## {title}未通過（{len(problems)} 項）", "", "| 位置 | 原因 | 建議修正 |", "|---|---|---|"]
    for path, reason, fix, line in problems:
        path = path.replace("\\", "/")
        where = (path or "工作流程") + (f":{line}" if line else "")
        message = f"{reason}。{fix}"
        if os.getenv("GITHUB_ACTIONS") == "true":
            fields = [f"title={title}未通過"]
            if path:
                fields.append("file=" + escape(path).replace(",", "%2C").replace(":", "%3A"))
                if line:
                    fields.append(f"line={line}")
            print(f"::error {','.join(fields)}::{escape(message)}")
        else:
            print(f"{where} — {message}", file=sys.stderr)
        cells = [html.escape(" ".join(text.split())).replace("|", "&#124;") for text in (where, reason, fix)]
        rows.append("| " + " | ".join(f"<code>{cell}</code>" for cell in cells) + " |")
    rows.extend(["", "請在同一個 PR 修正並推送更新，檢查會自動重跑。", ""])
    if summary := os.getenv("GITHUB_STEP_SUMMARY"):
        with Path(summary).open("a", encoding="utf-8") as output:
            output.write("\n".join(rows) + "\n")
    return 1


CHECKS = {
    "workflow": ("工作流程", "依錯誤訊息修正 YAML 或 Actions 語法，再執行 actionlint"),
    "tests": ("既有測試", "用 python -m unittest discover -s tests 重現並核對失敗的預期值"),
    "android": ("Android 建置", "修正該模組的編譯或相依設定，重跑 lintKotlin 和 assembleDebug"),
}


def run_check(kind: str, command: list[str]) -> int:
    title, fix = CHECKS[kind]
    problems = []
    details = []
    with subprocess.Popen(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True,
                          encoding="utf-8", errors="replace") as process:
        for raw in process.stdout:
            line = raw.strip()
            print("  " + raw.rstrip(), flush=True)
            # actionlint, Kotlin compiler and ktlint all report a file, line and column.
            local = line.removeprefix("e: ").removeprefix("file://").removeprefix(str(Path.cwd()) + os.sep)
            match = re.match(r"^(.+\.(?:kts?|java|xml|ya?ml)):(\d+):(?:\d+:?)?\s*(.+)$", local)
            if match:
                path, number, reason = match.groups()
                hint = fix
                if re.search(r"(?i)indent|whitespace|trailing comma|import ordering|line break|ktlint", reason):
                    hint = "在該模組執行 formatKotlin，檢查差異後再跑 lintKotlin"
                problems.append(Problem(path, reason, hint, int(number)))
            elif line.startswith(("> ", "Execution failed for task", "FAIL:", "ERROR:", "AssertionError:",
                                  "Could not ", "go: ", "Error:", "Exception in thread")):
                if not line.startswith(("> Task", "> Configure", "> Run with", "> Get more help")):
                    details.append(line[:400])
        if process.wait() == 0:
            return 0
    if not problems:
        reason = " / ".join(dict.fromkeys(details[:4])) or f"{command[0]} 結束碼 {process.returncode}，請查看上方步驟輸出"
        problems.append(Problem("", reason, fix))
    return report(title, problems)


if __name__ == "__main__":
    raise SystemExit(run_check(sys.argv[1], sys.argv[2:]))
