# Dandori 專案指南

## 專案簡介

Dandori（段取り，日文「事前安排、準備」，取「段取り八分」：準備做好，事情就完成八成）是一套**免費給餐飲業**的點餐與店務系統（細節由 `/discover` 釐清）：前台讓客人點餐（餐點、飲料、甜點）、管理會員；後台管理餐點、庫存與盤點、會員、員工值班表。

最初的想法筆記在 `SPEC.md`，正式規格在 `docs/product/`（尚未建立）。

## 開發心法

**一律照 `docs/dev-handbook.md`**：階段順序、問答文件格式、Phase 管理、進度格式、哪些事要使用者本人做。

## 使用者指令

- **「我要 COWORK」**：直接執行下面這行，用 Claude 桌面版開一個 Cowork 工作階段並附上本專案資料夾，不用再確認：

  ```powershell
  Start-Process 'claude://cowork/new?folder=D%3A%5Cgit%5CDandori'
  ```

## 專案原則

（待 `/discover` 定案後補上，例如：平台、是否需要後端、離線需求、隱私。）

## 文件結構

```
Dandori/
├── SPEC.md              # 最初的想法筆記（原樣保留）
├── CLAUDE.md            # AI 指南（本檔案）
├── docs/
│   ├── dev-handbook.md  # 開發心法
│   ├── progress.md      # 進度
│   └── product/
│       └── discover-qa.md   # 產品探索問答（WD）
└── .claude/
    └── skills/          # discover／tech-research／design／data-model／auth-design／progress
```

之後各階段產出的文件（`tech-decisions.md`、`design.md`、`data-model.md`、`auth-design.md`、`links.md`、`infra/` 等）到了那個階段才建立。

## 開發階段

見 `docs/progress.md`。
