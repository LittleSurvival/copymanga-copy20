# TheNano 網站

網站使用 React 和 Vite。請在 `page/` 內執行 npm 指令。需要 Node.js 22.12 以上、Python 3.11 以上、Git 與已登入的 GitHub CLI。

```sh
git fetch origin repo
npm ci
npm run dev
```

第一次啟動時，Vite 會呼叫 [清單產生器](../.github/scripts/website_catalog.py)，比對本機的 `origin/repo` 和 GitHub Releases，將已發布的書源資料及圖示寫入 `generated/`。若原倉庫的遠端名稱不同，先將其 `repo` 分支取回本機的 `origin/repo`，或指定已簽出該分支的目錄。

```sh
npm run catalog
npm run build
npm run preview
```

`npm run catalog` 重新產生本機資料。也可以用 `python ../.github/scripts/website_catalog.py --target-root <目錄>` 指定資料來源。預覽路徑為 `/copymanga-copy20/`。請勿提交 `generated/`、`node_modules/` 或 `dist/`。

## 維護書源開發教程

章節與連結定義在 [Contribute.jsx](src/Contribute.jsx)，教材放在 [src/tutorial/](src/tutorial/)。Vite 直接從 [HTML Demo](../example/zh/htmlexample/) 和 [REST Demo](../example/zh/restexample/) 讀取 Kotlin 與 Gradle 原檔，建置時一起打包。請保留這兩個範例目錄。若重新命名檔案或函式，請核對 `Source` 的檔名、節錄起訖、搜尋示範和預期結果。說明書的截圖順序由 [Guide.jsx](src/Guide.jsx) 管理。

## 發布與重試

GitHub Pages 的 **Settings → Pages → Build and deployment → Source** 需設為 **GitHub Actions**。

[網站工作流程](../.github/workflows/pages.yml) 在網站或上述兩個範例推上 main 時執行。[書源發布流程](../.github/workflows/publish-extensions.yml) 完成所有 Release 的檔案校驗後，也會呼叫它。流程會驗證 repo 分支的 APK 身分及簽章，依 APK 檔名查找唯一的正式 Release，核對 SHA-256，然後將清單與圖示打包到靜態網站。訪客無須查詢 GitHub API。

若網站建置失敗，先核對流程紀錄與發布資料，再從 Actions 手動執行 **Build and deploy TheNano Pages**，選擇 main。這只重建網站，不會重新發布 APK。
