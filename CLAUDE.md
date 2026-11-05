# Morsel 專案指南

## 專案簡介

Morsel 是一套點餐與店務系統（暫定，細節由 `/discover` 釐清）：前台讓客人點餐（餐點、飲料、甜點）、管理會員；後台管理餐點、庫存與盤點、會員、員工值班表。

最初的想法筆記在 `SPEC.md`，正式規格在 `docs/product/`（尚未建立）。

## 開發心法

**一律照 `docs/dev-handbook.md`**：階段順序、問答文件格式、Phase 管理、進度格式、哪些事要使用者本人做。

## 專案原則

（待 `/discover` 定案後補上，例如：平台、是否需要後端、離線需求、隱私。）

## 文件結構

```
Morsel/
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
