"""Validate PR paths locally and from GitHub's file list on the default branch."""

import json
import os
import subprocess
from pathlib import Path
from urllib.parse import urlencode

from pr_feedback import Problem, report

ROOTS = {"core", "lib", "src"}


def extension_test(path):
    parts = path.split("/")
    if len(parts) >= 4 and parts[0] in {"src", "example"} and parts[3].casefold() == "tests":
        return Problem(path, "書源的 tests/ 只保留在本機", "請將測試檔移出 PR，改在 PR 說明驗證結果")
    return None


def scope_problems(paths):
    for path in sorted(set(paths)):
        if problem := extension_test(path):
            yield problem
            continue
        parts = path.split("/")
        if (len(parts) < 2 or parts[0] not in ROOTS or "\\" in path
                or any(part in {"", ".", ".."} for part in parts)):
            yield Problem(path, "PR 只允許修改 core/、lib/ 和 src/",
                          "請從 PR 移除此變更。新增、刪除、改名和搬移都會檢查")


def api(path, *args):
    return json.loads(subprocess.check_output(["gh", "api", path, *args]))


def check_remote():
    run = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text(encoding="utf-8"))["workflow_run"]
    url = f"repos/{os.environ['GITHUB_REPOSITORY']}/pulls"
    pulls = run["pull_requests"]
    if not pulls:
        # Fork runs can omit the linked PR. Identify it by its owner, branch and commit.
        head = f"{run['head_repository']['owner']['login']}:{run['head_branch']}"
        pulls = api(url + "?" + urlencode({"state": "open", "head": head, "base": "main"}))
    numbers = {pr["number"] for pr in pulls if pr["base"]["ref"] == "main" and pr["head"]["sha"] == run["head_sha"]}
    if len(numbers) != 1:
        return report("PR 路徑", [Problem("", "無法確認對應的 main PR", "請在最新的 PR 提交重跑檢查")])

    url += f"/{numbers.pop()}"
    pages = api(url + "/files?per_page=100", "--paginate", "--slurp")
    files = [item for page in pages for item in page]
    current = api(url)
    if current["head"]["sha"] != run["head_sha"] or current["base"]["ref"] != "main":
        return report("PR 路徑", [Problem("", "PR 的提交或目標分支已變更", "請以最新的 PR 檢查結果為準")])
    if not files or len(files) != current["changed_files"]:
        return report("PR 路徑", [Problem("", "未取得完整的變更清單", "請檢查 PR 差異，必要時拆分過大的 PR")])
    paths = [item["filename"] for item in files]
    paths.extend(item["previous_filename"] for item in files if item["status"] == "renamed")
    return report("PR 路徑", list(scope_problems(paths)))


if __name__ == "__main__":
    raise SystemExit(check_remote())
# Temporary PR path validation.
