# 生存要素文档站点

本目录是“生存要素”开发者文档的 MkDocs Material 源文件，发布在：

<https://docs.moerain.cn/survival-elements/>

## 本地预览

```powershell
pip install mkdocs-material
mkdocs serve
```

## 构建

```powershell
mkdocs build --clean
```

产物在 `site/`。将 `site/` 的内容复制到 [EastCation/docs](https://github.com/EastCation/docs) 仓库 `gh-pages` 分支的 `survival-elements/` 目录，再提交推送即可。

站点使用 `use_directory_urls: false`，页面输出为 `.html`，与主站 `docs.moerain.cn` 的风格和 URL 形式保持一致。主站目前只有构建后的 HTML，没有 MkDocs 源文件，因此主页导航中的“生存要素”入口是直接写入 `index.html` 等页面的；如果以后重新生成主站，需要重新添加该入口，或在主页简介中保留指向 `/survival-elements/` 的链接。
