---
name: tech-research
description: 技術研究 - 在產品規格定案後，研究並收斂技術選型（平台、後端、資料庫、狀態管理、測試、部署）。當需要比較技術方案或做架構決策時使用。
disable-model-invocation: true
allowed-tools: Read Edit Write WebSearch WebFetch
---

# 技術研究

做法遵守 `docs/dev-handbook.md`。

## 進場條件

- `docs/product/discover-qa.md` 的「待確認」已清空。**產品題還沒定案前不開技術題**；若用戶叫你進場時還有未定的 WD，先回報「哪些 WD 未定、哪些會牽動前提」，不要直接出題。
- 已定案的決策以 `docs/tech-decisions.md` 為準，不重新比較；新需求動搖既有決策時，先回報衝突與理由，由用戶決定。

## 研究範圍（依產品規格挑需要的）

1. 平台與框架（網頁、行動 App、桌面 POS）
2. 後端與資料庫（要不要後端、雲端或自架、離線需求）
3. 身分與權限
4. 狀態管理與架構分層
5. 自動化測試（單元、資料庫、截圖、端對端）與 CI／CD
6. 部署與雲端資源（寫成 IaC，放 `infra/`）

## 評估條件

每個方案用同一組條件比較：符合產品原則、維護狀態與社群、學習與實作成本、營運成本、對效能與體積的影響。

## 執行步驟

1. 讀取 `docs/tech-decisions.md`、`SPEC.md`、`docs/product/`
2. 用 WebSearch 查最新資訊（版本、維護狀態、已知限制），附來源
3. 每個待決定的技術點寫成題目，放進 `docs/tech-qa.md`「待確認」，題號 `TQ-xx`；需要比較時附比較表；需要產品取捨的標 ⚠、牴觸前提的標 🚩
4. 對話只回報新增了哪幾題、建議先回答哪一題
5. 用戶回答後：移到「已確認」，並把決策追加到 `docs/tech-decisions.md`（D-xx：背景、方案比較、選擇與理由、風險）

## 完成後

- `docs/tech-decisions.md` 涵蓋所有定案決策
- 更新 `docs/progress.md`
