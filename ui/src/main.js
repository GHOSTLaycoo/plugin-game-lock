(() => {
  const { definePlugin } = window.HaloUiShared;
  const { VDropdownItem } = window.HaloComponents;
  const { markRaw } = window.Vue;

  // Halo 的 annotations 只存字符串，字段及默认值与后端 LockRules 保持一致。
  const DEFAULTS = {
    gameLock: 'off',
    gameLockLevel: 'normal',
    gameLockMinutes: '60',
    gameLockMessage: '',
  };

  function createDialog(title) {
    const dialog = document.createElement('dialog');
    dialog.style.cssText =
      'padding:0;border:0;border-radius:14px;width:min(425px,94vw);margin:auto;color:#203445;background:white;box-shadow:0 18px 80px #0003';
    dialog.innerHTML = /* HTML */ `
      <form style="padding:24px;font:14px/1.55 system-ui;display:grid;gap:14px">
        <header>
          <strong style="font-size:18px">游戏锁配置</strong>
          <div style="color:#64748b;overflow-wrap:anywhere"></div>
        </header>
        <label>
          全文游戏锁
          <select name="gameLock">
            <option value="off">关闭，直接阅读全文</option>
            <option value="random">随机游戏</option>
          </select>
        </label>
        <label>
          难度
          <select name="gameLockLevel">
            <option value="easy">简单</option>
            <option value="normal">普通</option>
            <option value="hard">困难</option>
          </select>
        </label>
        <label>
          解锁时效
          <select name="gameLockMinutes">
            <option value="10">10 分钟</option>
            <option value="60">1 小时</option>
            <option value="1440">1 天</option>
            <option value="10080">7 天</option>
          </select>
        </label>
        <label>
          通关提示文案
          <input name="gameLockMessage" maxlength="100" placeholder="挑战成功，已解锁全文！" />
        </label>
        <small style="color:#64748b">
          仅保护前台正文。摘要可能公开，请手动填写不含正文的摘要。
        </small>
        <div role="status" style="color:#b34132">正在读取配置…</div>
        <footer style="display:flex;justify-content:flex-end;gap:16px">
          <button type="button">取消</button>
          <button
            disabled
            type="submit"
            style="background:#165e53;color:white;border-radius:7px;padding:8px 20px"
          >
            保存
          </button>
        </footer>
      </form>
    `;

    dialog.querySelector('header div').textContent = title;
    dialog.querySelector('button[type=button]').onclick = () => dialog.close();
    dialog.onclose = () => dialog.remove();
    dialog.querySelectorAll('select,input').forEach((field) => {
      field.style.cssText =
        'display:block;margin-top:4px;border:1px solid #cbd5e1;padding:8px;width:100%;background:white;color:#203445;border-radius:6px';
    });
    return dialog;
  }

  // 游戏列表以服务端注册表为准，关闭和随机只是配置方式。
  function populate(form, annotations, games) {
    const gameSelect = form.elements.namedItem('gameLock');
    const random = gameSelect.querySelector('[value=random]');
    for (const { code, name } of games) {
      gameSelect.add(new Option(name, code), random);
    }

    const saved = annotations.gameLock;
    if (
      saved &&
      saved !== 'enabled' &&
      !Array.from(gameSelect.options).some((option) => option.value === saved)
    ) {
      // 未安装的游戏继续保留原值，避免编辑其他字段时意外切换或取消上锁。
      gameSelect.add(new Option('原游戏暂不可用', saved), random);
    }
    for (const [key, fallback] of Object.entries(DEFAULTS)) {
      const field = form.elements.namedItem(key);
      const value = annotations[key] ?? fallback;
      field.value = key === 'gameLockLevel' ? value.trim().toLowerCase() : value;
      if (field.selectedIndex === -1) {
        // 兼容早期非标准开启值，避免仅调整时效时意外关闭全文锁。
        field.value = key === 'gameLock' ? 'lights' : fallback;
      }
    }
  }

  async function configure(item) {
    const url =
      '/apis/content.halo.run/v1alpha1/posts/' + encodeURIComponent(item.post.metadata.name);
    const dialog = createDialog(item.post.spec.title);
    const form = dialog.querySelector('form');
    const submit = form.querySelector('[type=submit]');
    const status = form.querySelector('[role=status]');
    let post;

    form.onsubmit = async (event) => {
      event.preventDefault();
      if (!post || submit.disabled) {
        return;
      }
      submit.disabled = true;
      status.textContent = '保存中…';
      try {
        const annotations = (post.metadata.annotations ??= {});
        Object.assign(annotations, Object.fromEntries(new FormData(form)));
        // 即使选择相同的难度，重新保存也应使之前的关卡和通关凭据失效。
        annotations.gameLockRevision = String(Date.now());
        await window.axios.put(url, post);
        dialog.close();
      } catch {
        status.textContent = '保存失败，请检查编辑权限，刷新后重试。';
        submit.disabled = false;
      }
    };

    document.body.append(dialog);
    dialog.showModal();
    try {
      // 列表记录可能已过期，读取最新的文章版本并保留其他插件的元数据。
      const [article, catalog] = await Promise.all([
        window.axios.get(url),
        window.axios.get('/game-lock/v2/games'),
      ]);
      if (!Array.isArray(catalog.data) || !catalog.data.length) {
        throw new Error('没有可用的游戏');
      }
      post = article.data;
      populate(form, post.metadata.annotations ?? {}, catalog.data);
      status.textContent = '';
      submit.disabled = false;
    } catch {
      status.textContent = '读取文章或游戏列表失败，请检查权限并刷新后重试。';
    }
  }

  window['game-lock'] = definePlugin({
    extensionPoints: {
      'post:list-item:operation:create': (post) => [
        {
          priority: 15,
          component: markRaw(VDropdownItem),
          label: '游戏锁配置',
          action: (item) => configure(item || post.value),
        },
      ],
    },
  });
})();
