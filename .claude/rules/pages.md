---
paths:
  - "src/main/resources/templates/**"
  - "src/main/resources/static/**"
---

# Page rules

- Plain HTML forms that work with no JavaScript, on a cheap phone with a weak signal.
- Use `th:action` on every form, so the hidden safety token is added. Use `th:text`, never `th:utext`.
- No inline styles, inline scripts or outside files. The page rules in `SecurityConfig` block them, so fix the page and leave the rules alone.
- Every input has a `<label>`, the right `type` and `autocomplete`, and its problem message beside it.
- Reuse the classes in `app.css`: square edges, heavy lines, one yellow button per page. No rounded cards, gradients or downloaded fonts.
- Look at the page at 390 pixels wide, in light and dark, before you call it done.
