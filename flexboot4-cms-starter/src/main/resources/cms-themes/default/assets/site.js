(() => {
  const THEME_KEY = 'flexboot4_cms_theme';

  function applyTheme(theme) {
    document.documentElement.setAttribute('data-theme', theme);
    const btn = document.getElementById('cmsThemeToggle');
    if (btn) {
      btn.textContent = theme === 'dark' ? '浅色' : '深色';
    }
  }

  const savedTheme = localStorage.getItem(THEME_KEY);
  const preferDark = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;
  applyTheme(savedTheme || (preferDark ? 'dark' : 'light'));

  document.addEventListener('DOMContentLoaded', () => {
    const themeToggle = document.getElementById('cmsThemeToggle');
    if (themeToggle) {
      themeToggle.addEventListener('click', () => {
        const next = document.documentElement.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
        localStorage.setItem(THEME_KEY, next);
        applyTheme(next);
      });
    }

    const mobileToggle = document.getElementById('cmsMobileToggle');
    const mobileDrawer = document.getElementById('cmsMobileDrawer');
    if (mobileToggle && mobileDrawer) {
      mobileToggle.addEventListener('click', () => {
        mobileDrawer.classList.toggle('open');
      });
    }

    // 阅读进度条 & 文章大纲 TOC & 代码块复制
    const articleBody = document.getElementById('cmsArticleContent');
    const progressBar = document.getElementById('cmsReadingProgress');
    if (articleBody && progressBar) {
      const updateProgress = () => {
        const total = document.documentElement.scrollHeight - window.innerHeight;
        const pct = total > 0 ? Math.min(100, Math.max(0, (window.scrollY / total) * 100)) : 0;
        progressBar.style.width = `${pct.toFixed(1)}%`;
      };
      window.addEventListener('scroll', updateProgress, { passive: true });
      updateProgress();

      const tocList = document.getElementById('cmsTocList');
      const tocCard = document.getElementById('cmsTocCard');
      if (tocList && tocCard) {
        const headings = articleBody.querySelectorAll('h2, h3');
        if (headings.length === 0) {
          tocCard.style.display = 'none';
        } else {
          headings.forEach((heading, idx) => {
            if (!heading.id) {
              heading.id = `heading-${idx + 1}`;
            }
            const li = document.createElement('li');
            li.className = `toc-item level-${heading.tagName === 'H3' ? '3' : '2'}`;
            const link = document.createElement('a');
            link.href = `#${heading.id}`;
            link.textContent = heading.textContent || '';
            li.appendChild(link);
            tocList.appendChild(li);
          });
        }
      }

      articleBody.querySelectorAll('pre').forEach((pre) => {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'copy-code-btn';
        btn.textContent = '复制';
        btn.addEventListener('click', async () => {
          const code = pre.querySelector('code')?.textContent ?? pre.textContent ?? '';
          try {
            await navigator.clipboard.writeText(code);
            btn.textContent = '已复制';
            setTimeout(() => {
              btn.textContent = '复制';
            }, 1500);
          } catch {
            btn.textContent = '失败';
          }
        });
        pre.appendChild(btn);
      });

      const articleId = articleBody.getAttribute('data-article-id');
      if (articleId && window.location.protocol.startsWith('http')) {
        fetch(`/api/public/cms/articles/${encodeURIComponent(articleId)}/view`, {
          method: 'POST',
          keepalive: true,
        }).catch(() => {});
      }
    }

    // 静态站内搜索
    const searchRoot = document.getElementById('cmsSearchApp');
    if (searchRoot) {
      initStaticSearch(searchRoot);
    }
  });

  async function initStaticSearch(root) {
    const basePath = root.getAttribute('data-base-path') || '../';
    const keywordInput = document.getElementById('cmsSearchKeyword');
    const categorySelect = document.getElementById('cmsSearchCategory');
    const tagSelect = document.getElementById('cmsSearchTag');
    const resultContainer = document.getElementById('cmsSearchResults');
    const countLabel = document.getElementById('cmsSearchCount');

    let records = [];
    const inlineEl = document.getElementById('cms-search-data');
    if (inlineEl && inlineEl.textContent) {
      try {
        records = JSON.parse(inlineEl.textContent);
      } catch {
        records = [];
      }
    }
    if ((!records || records.length === 0) && window.location.protocol.startsWith('http')) {
      try {
        const resp = await fetch(`${basePath}search-index.json`);
        if (resp.ok) {
          records = await resp.json();
        }
      } catch {
        records = [];
      }
    }

    const params = new URLSearchParams(window.location.search);
    if (keywordInput && params.get('q')) {
      keywordInput.value = params.get('q') || '';
    }
    if (categorySelect && params.get('cat')) {
      categorySelect.value = params.get('cat') || '';
    }
    if (tagSelect && params.get('tag')) {
      tagSelect.value = params.get('tag') || '';
    }

    const renderResults = () => {
      const kw = (keywordInput?.value || '').trim().toLowerCase();
      const cat = categorySelect?.value || '';
      const tag = tagSelect?.value || '';

      const matched = records.filter((item) => {
        if (cat && item.categoryCode !== cat) {
          return false;
        }
        if (tag && !(item.tagIds || []).includes(tag)) {
          return false;
        }
        if (!kw) {
          return true;
        }
        const haystack = [
          item.title,
          item.summary,
          item.author,
          item.categoryName,
          ...(item.tagNames || []),
        ]
          .filter(Boolean)
          .join(' ')
          .toLowerCase();
        return haystack.includes(kw);
      });

      if (countLabel) {
        countLabel.textContent = `共找到 ${matched.length} 篇相关内容`;
      }
      if (!resultContainer) {
        return;
      }
      if (matched.length === 0) {
        resultContainer.innerHTML =
          '<div class="empty-state">未找到匹配的内容，请更换关键词或筛选条件重试。</div>';
        return;
      }

      resultContainer.innerHTML = `<div class="card-grid">${matched
        .map((item) => {
          const cover = resolveUrl(basePath, item.coverPath || 'assets/default-cover.svg');
          const url = resolveUrl(basePath, item.relativePath);
          const tagsHtml = (item.tagNames || [])
            .map((name) => `<span class="tag-chip">${escapeHtml(name)}</span>`)
            .join('');
          return `
            <a class="article-card" href="${escapeHtml(url)}">
              <div class="card-cover-wrap">
                <img class="card-cover" src="${escapeHtml(cover)}" alt="${escapeHtml(item.title)}">
              </div>
              <div class="card-body">
                <div class="card-meta-top">
                  <span class="badge badge-category">${escapeHtml(item.categoryName || '未分类')}</span>
                  <span>${escapeHtml(item.publishTimeText || '')}</span>
                </div>
                <h3 class="card-title">${escapeHtml(item.title)}</h3>
                <p class="card-summary">${escapeHtml(item.summary || '')}</p>
                <div class="card-tags">${tagsHtml}</div>
                <div class="card-footer">
                  <span>${escapeHtml(item.author || '编辑部')}</span>
                  <span>阅读 ${item.viewCount ?? 0}</span>
                </div>
              </div>
            </a>`;
        })
        .join('')}</div>`;
    };

    keywordInput?.addEventListener('input', renderResults);
    categorySelect?.addEventListener('change', renderResults);
    tagSelect?.addEventListener('change', renderResults);
    renderResults();
  }

  function resolveUrl(basePath, path) {
    if (!path) return basePath;
    if (
      path.startsWith('http://') ||
      path.startsWith('https://') ||
      path.startsWith('/') ||
      path.startsWith('#') ||
      path.startsWith('data:')
    ) {
      return path;
    }
    return `${basePath}${path}`;
  }

  function escapeHtml(str) {
    return String(str ?? '')
      .replaceAll('&', '&amp;')
      .replaceAll('<', '&lt;')
      .replaceAll('>', '&gt;')
      .replaceAll('"', '&quot;')
      .replaceAll("'", '&#39;');
  }
})();
