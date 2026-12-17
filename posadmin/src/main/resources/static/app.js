const endpoints = {
    skus: { url: '/api/admin/skus', cols: ['skuId', 'skuCode', 'skuName', 'sellprice', 'syncVersion'] },
    sites: { url: '/api/admin/sites', cols: ['siteId', 'siteCode', 'siteName', 'isActive'] },
    terminals: { url: '/api/admin/terminals', cols: ['terminalId', 'terminalCode', 'siteId', 'terminalName', 'isActive'] },
    users: { url: '/api/admin/users', cols: ['userId', 'username', 'fullName', 'roleId', 'isActive'] },
    promos: { url: '/api/admin/promos', cols: ['promoId', 'promoCode', 'promoName', 'promoType', 'isActive'] }
};

async function loadTab(tab) {
    document.querySelectorAll('nav button').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.tab === tab);
    });
    const cfg = endpoints[tab];
    const res = await fetch(cfg.url);
    const rows = await res.json();
    const content = document.getElementById('content');
    const headers = cfg.cols.map(c => `<th>${c}</th>`).join('');
    const body = rows.map(r => `<tr>${cfg.cols.map(c => `<td>${r[c] ?? ''}</td>`).join('')}</tr>`).join('');
    content.innerHTML = `<table><thead><tr>${headers}</tr></thead><tbody>${body}</tbody></table>`;
}

document.querySelectorAll('nav button').forEach(btn => {
    btn.addEventListener('click', () => loadTab(btn.dataset.tab));
});

loadTab('skus');
