---
name: progress
description: 進度管理 - 檢視與更新 docs/progress.md，說明目前做什麼、下一步、還差多少。使用者輸入 /progress 或問「現在進度」「還差多少」時使用。
allowed-tools: Read Edit
---

# 進度管理

格式與規則照 `docs/dev-handbook.md`〈進度〉。

## 規則

- `docs/progress.md` **只放階段與進度**，細節靠文件引用；每個階段後面括號寫對應文件，不能刪。
- 開頭兩行：`Current focus`、`Next action`。
- `## Phase N 階段進度：XX%`，各階段一行進度條（例如 `[#####-----] 50%`）。
- 開發追蹤用勾選清單；待辦分清楚 👤（使用者本人）與 🤖（AI）。
- **即時更新**：做完一項當場打勾，不事後補。
- 文件清單分 Phase：第一個 Phase 標「建立」、之後標「修改」。
- 最後是 `## Blockers`。

## 執行步驟

1. 讀取 `docs/progress.md`、`docs/` 各文件與各問答文件的「待確認」
2. 判斷已完成、進行中、下一步
3. 更新 `docs/progress.md`（最後更新日期、百分比、勾選、Blockers）
4. 對話用條列回報：整體百分比、剩下幾件事（照順序、標 👤／🤖）、卡點
