---
name: web-doc-crawler
description: >
  Technical documentation website crawler and local archiver.
  Use this skill when the user wants to batch download/save/crawl an online technical documentation website (like LVGL, RT-Thread, ESP-IDF, etc.) to local Markdown files.
  Also triggers on requests like "save this doc site locally", "crawl the docs", "download all pages from this manual",
  "convert this online documentation to markdown", "archive a documentation website".
  This skill handles the complete workflow: link discovery, batch fetching, content cleaning, and index generation.
compatibility:
  - tools: shell__execute_command, shell__write_file, shell__read_file, shell__list_directory, mcp__bailian_web_parser, mcp__bailian_get_sub_url
  - python_packages: requests, beautifulsoup4, markdownify
---

# Web Documentation Crawler Skill

A general-purpose skill for crawling online technical documentation websites and saving them as clean, organized local Markdown files.

## When to use this skill

Trigger this skill when the user wants to:
- Batch download/save an entire online documentation site to local Markdown
- Crawl a technical manual or API reference website
- Archive an online documentation for offline reading
- Convert HTML documentation to organized Markdown files
- "Save this page and all its sub-pages as Markdown"

## Core Workflow

The overall process has **5 phases**:

1. **Discover** - Analyze the starting page to extract all documentation links
2. **Scope** - Filter links, remove ads/branding/non-technical pages, build URL list
3. **Crawl** - Batch fetch all pages with Python, convert HTML to Markdown
4. **Clean** - Remove source annotations, code block line numbers, empty boilerplate
5. **Index** - Generate a README index file for easy navigation

---

## Phase 1: Discover Links

Start by fetching the user-provided URL to discover all linked documentation pages.

### Steps:
1. Use `mcp__bailian_web_parser` to get the page content and extract all links
2. If that fails due to rate limiting, use `mcp__bailian_get_sub_url` instead
3. Analyze the page structure to understand the document tree (sections, chapters, etc.)
4. Identify the **base URL pattern** - most documentation sites use a consistent URL base

**Important**: Note which links are relative paths and convert them to absolute URLs properly.

---

## Phase 2: Scope the Document Set

Filter the discovered links to build the final URL list for crawling.

### Inclusion criteria (technical content to KEEP):
- API references, function documentation
- Tutorials, guides, how-to articles
- Architecture overviews, concept explanations
- Widget/component references
- Porting/configuration guides
- Changelogs (if technical)

### Exclusion criteria (REMOVE):
- **About us / Company info** - pure brand introduction, team bios
- **Contact pages** - address, phone, email only
- **Copyright / Legal pages** - licenses without technical content
- **Empty placeholder pages** - "Coming soon", "Under construction"
- **Download redirect pages** - pages that only contain download links without technical content
- **Advertising or promotional pages**
- **Pages with no substantive technical content** (< 1KB after conversion usually indicates this)

### Build the URL list:

Create a list of tuples/records with this structure for each page:
```
(filename_key, page_title, full_url)
```

- `filename_key`: A short, filesystem-safe identifier (e.g., `03_overview_07_font`)
- Use numeric prefixes for ordering when the site has a clear structure
- Organize into logical sections based on the site's navigation

### User Confirmation

Before proceeding to the crawl phase, **present the plan to the user**:
- Total number of pages to crawl
- Section organization (grouped by category)
- Which pages will be excluded and why
- Ask if they want to add/remove any pages

---

## Phase 3: Crawl and Convert

### Setup

1. Create the output directory (e.g., `docs_site_name/`)
2. Check that required Python packages are installed:
   ```bash
   pip install beautifulsoup4 markdownify requests
   ```

### Write and execute a Python crawler script

Create a Python script with the following characteristics:

```python
import os
import time
import requests
from bs4 import BeautifulSoup
from markdownify import markdownify as md

BASE_URL = "https://example.com/docs/"
OUTPUT_DIR = "output_docs"
HEADERS = {"User-Agent": "Mozilla/5.0 (compatible; DocCrawler/1.0)"}

# All pages to crawl: (filename, title, url)
PAGES = [
    # ("section_name_page_name", "Display Title", "https://..."),
]

def fetch_page(url):
    """Fetch a page with rate limiting friendly headers"""
    try:
        resp = requests.get(url, headers=HEADERS, timeout=30)
        resp.encoding = 'utf-8'
        return resp.text if resp.status_code == 200 else None
    except Exception:
        return None

def extract_content(html):
    """Extract main content from common doc site HTML structures"""
    soup = BeautifulSoup(html, 'html.parser')
    # Remove non-content elements
    for elem in soup.select('script, style, nav, footer, header, .footer, .headerlink'):
        elem.decompose()
    # Try common doc site content selectors
    content = (
        soup.select_one('div[role="main"]')
        or soup.select_one('article')
        or soup.select_one('.document .body')
        or soup.select_one('.content')
        or soup.select_one('body')
    )
    return content

def html_to_markdown(elem, title):
    """Convert HTML element to clean Markdown"""
    text = md(str(elem), heading_style="ATX", bullets="-", strip=["img"])
    # Clean up excessive blank lines
    lines = [l for l in text.split('\n') if l.strip() or True]
    # Add title header
    return f"# {title}\n\n---\n\n{text}"

def main():
    os.makedirs(OUTPUT_DIR, exist_ok=True)
    total = len(PAGES)

    for i, (fname, title, url) in enumerate(PAGES, 1):
        print(f"[{i}/{total}] {title}")
        html = fetch_page(url)
        if not html:
            print(f"  [FAIL] {url}")
            continue
        elem = extract_content(html)
        if not elem:
            print(f"  [FAIL] No content found")
            continue
        md_content = html_to_markdown(elem, title)
        filepath = os.path.join(OUTPUT_DIR, f"{fname}.md")
        with open(filepath, 'w', encoding='utf-8') as f:
            f.write(md_content)
        print(f"  [OK] Saved ({os.path.getsize(filepath)/1024:.1f} KB)")
        time.sleep(0.8)  # Rate limiting

    print(f"\nDone! {total} pages crawled.")

if __name__ == "__main__":
    main()
```

### Key design decisions for the crawler:

1. **Rate limiting**: ALWAYS add a delay between requests (0.5-1.0 seconds) to avoid being rate-limited or banned
2. **Content extraction**: Use multiple fallback selectors for different doc site themes (Sphinx RTD, Docusaurus, GitBook, MkDocs, etc.)
3. **Encoding**: Always set `resp.encoding = 'utf-8'` for Chinese/non-ASCII content
4. **Error resilience**: Each page fetch should be independent - one failure shouldn't stop the entire crawl
5. **Progress reporting**: Show progress for each page so the user can track status

---

## Phase 4: Clean the Markdown Files

After crawling, run a cleanup pass on all generated Markdown files.

### What to remove:

1. **Source annotations** - Lines like:
   - `> 来源: ...`
   - `> 本文档由自动抓取生成`
   - `*This page was automatically generated*`
   - Any "source" or "generated" disclaimer added by the crawler

2. **Code block line numbers** - Many doc sites show line numbers in code blocks:
   ```
    1    some_code();
    2    more_code();
   ```
   These should be stripped to clean code.

3. **Excessive blank lines** - Compress 3+ consecutive blank lines to at most 2

### Implementation:

Write a `clean_md.py` script:

```python
import os
import re

DOCS_DIR = "output_docs"

def clean_file(filepath):
    with open(filepath, 'r', encoding='utf-8') as f:
        content = f.read()

    original = content

    # 1. Remove source/generated annotations
    patterns = [
        r'> 来源: .*?\n',
        r'> .*?自动抓取.*?\n',
        r'> This page was automatically.*?\n',
    ]
    for pat in patterns:
        content = re.sub(pat, '', content)

    # 2. Remove code block line numbers
    lines = content.split('\n')
    in_code = False
    result = []
    for line in lines:
        if line.strip().startswith('```'):
            in_code = not in_code
            result.append(line)
            continue
        if in_code:
            # Remove line number prefix: "1    " or " 1   " or "1\t"
            cleaned = re.sub(r'^\s*\d+\s{2,}', '', line)
            cleaned = re.sub(r'^\s*\d+\t', '', cleaned)
            # Remove isolated line numbers on their own line
            if cleaned.strip().isdigit():
                cleaned = ''
            result.append(cleaned)
        else:
            result.append(line)

    content = '\n'.join(result)

    # 3. Compress excessive blank lines
    content = re.sub(r'\n{3,}', '\n\n', content)

    if content != original:
        with open(filepath, 'w', encoding='utf-8') as f:
            f.write(content)
        return True
    return False
```

---

## Phase 5: Generate Index

Create a `README.md` index file in the output directory for easy navigation.

### Format:

```markdown
# Documentation Title

> Source: [Site Name](original_url)
> Crawled on: YYYY-MM-DD
> Total: N pages

---

## Table of Contents

### Section Name

- [Page Title](filename.md)
- [Another Page](another_file.md)

### Another Section

- ...
```

Organize the index to mirror the original site's navigation structure. Group pages by section/category.

Run `dir` or `ls` to verify all files are present before presenting the final result to the user.

---

## Error Handling & Edge Cases

### Rate Limiting (HTTP 429)
- If the site returns 429, increase the delay between requests to 2-3 seconds
- Consider using a rotating User-Agent pool if the site is aggressive
- If using the MCP tools directly fails with 429, switch to the Python script approach

### JavaScript-Rendered Content
- If the page content is loaded via JavaScript, the simple HTTP approach won't work
- Inform the user that this skill works best with server-rendered documentation sites
- Suggest that if JS rendering is required, they may need a headless browser approach

### Authentication
- If the docs require login, inform the user and ask for credentials/cookies
- Add cookie headers to requests if provided

### Large Sites (100+ pages)
- For very large sites, crawl in batches and inform the user of progress
- Suggest focusing on specific sections rather than the entire site

### Non-Standard HTML Structures
- Some doc sites use custom theme structures
- If the default content selectors fail, inspect the page and add custom selectors
- Common fallback: `soup.find('main')`, `soup.find('.post-content')`, etc.

---

## Output Structure

```
output_docs/
├── README.md              <-- Index file (entry point)
├── section1_page1.md
├── section1_page2.md
├── section2_page1.md
└── ...
```

All files are clean Markdown (.md) format, compatible with any Markdown reader, editor, or static site generator.
