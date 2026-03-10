let appData = [];

document.addEventListener('DOMContentLoaded', () => {
    loadRegistry();
});

function openTab(tabName) {
    document.querySelectorAll('.tab-content').forEach(el => el.style.display = 'none');
    document.querySelectorAll('.tab-link').forEach(el => el.classList.remove('active'));
    document.getElementById(tabName).style.display = 'block';
    if(event) event.currentTarget.classList.add('active');
    
    if (tabName === 'heatmap') renderHeatmap();
    if (tabName === 'zerousage') renderZeroUsage();
    if (tabName === 'deprecation') renderDeprecations();
}

function loadRegistry() {
    fetch('/bin/component-auditor/registry')
        .then(res => res.json())
        .then(data => {
            appData = data;
            renderRegistry();
            // refreshing current tab data
            const activeTab = document.querySelector('.tab-content[style*="block"]').id;
            openTab(activeTab);
        });
}

function renderRegistry() {
    const tbody = document.querySelector('#registry-table tbody');
    if (!tbody) return;
    tbody.innerHTML = '';
    appData.forEach(comp => {
        const row = document.createElement('tr');
        row.innerHTML = `
            <td>${comp.resourceType}</td>
            <td>${comp.group}</td>
            <td>${comp.title}</td>
            <td>${comp.usageCount}</td>
            <td>${comp.deprecated ? '✅' : ''}</td>
            <td>${comp.lastModified ? new Date(comp.lastModified).toLocaleString() : ''}</td>
        `;
        tbody.appendChild(row);
    });
}

function renderHeatmap() {
    const sorted = [...appData].sort((a,b) => b.usageCount - a.usageCount);
    const tbody = document.querySelector('#heatmap-table tbody');
    if (!tbody) return;
    tbody.innerHTML = '';
    sorted.forEach(comp => {
        const row = document.createElement('tr');
        let heatClass = 'heat-zero';
        if (comp.usageCount > 50) heatClass = 'heat-high';
        else if (comp.usageCount > 10) heatClass = 'heat-medium';
        else if (comp.usageCount > 0) heatClass = 'heat-low';
        
        row.className = heatClass;
        row.innerHTML = `
            <td>${comp.resourceType}</td>
            <td>${comp.usageCount}</td>
            <td><button onclick="showUsageDetails('${comp.resourceType}')">View Uses</button></td>
        `;
        tbody.appendChild(row);
    });
}

function renderZeroUsage() {
    const zeros = appData.filter(c => c.usageCount === 0);
    const tbody = document.querySelector('#zero-table tbody');
    if (!tbody) return;
    tbody.innerHTML = '';
    zeros.forEach(comp => {
        const row = document.createElement('tr');
        row.innerHTML = `
            <td>${comp.resourceType}</td>
            <td>
                ${comp.deprecated ? 'Deprecated' : `<button onclick="deprecate('${comp.resourceType}', 'Zero usage')">Mark Deprecated</button>`}
            </td>
        `;
        tbody.appendChild(row);
    });
}

function renderDeprecations() {
    const deprecated = appData.filter(c => c.deprecated);
    const tbody = document.querySelector('#deprecation-table tbody');
    if (!tbody) return;
    tbody.innerHTML = '';
    deprecated.forEach(comp => {
        const row = document.createElement('tr');
        row.innerHTML = `
            <td>${comp.resourceType}</td>
            <td>Deprecated</td>
            <td><button onclick="removeDeprecation('${comp.resourceType}')">Remove</button></td>
        `;
        tbody.appendChild(row);
    });
}

function showUsageDetails(rt) {
    document.getElementById('modal-title').innerText = 'Usage Details: ' + rt;
    const tbody = document.querySelector('#usage-detail-table tbody');
    tbody.innerHTML = '<tr><td colspan="2">Loading...</td></tr>';
    document.getElementById('usage-modal').style.display = 'block';
    
    fetch('/bin/component-auditor/usage?resourceType=' + encodeURIComponent(rt))
        .then(res => res.json())
        .then(data => {
            tbody.innerHTML = '';
            data.forEach(rec => {
                const tr = document.createElement('tr');
                tr.innerHTML = `<td>${rec.pagePath}</td><td>${rec.componentPath}</td>`;
                tbody.appendChild(tr);
            });
        });
}

function closeModal() {
    document.getElementById('usage-modal').style.display = 'none';
}

function deprecate(rt, reason) {
    const formData = new URLSearchParams();
    formData.append('resourceType', rt);
    formData.append('reason', reason);
    formData.append('action', 'mark');
    
    fetch('/bin/component-auditor/deprecate', {
        method: 'POST',
        body: formData
    }).then(() => loadRegistry());
}

function removeDeprecation(rt) {
    const formData = new URLSearchParams();
    formData.append('resourceType', rt);
    formData.append('action', 'remove');
    
    fetch('/bin/component-auditor/deprecate', {
        method: 'POST',
        body: formData
    }).then(() => loadRegistry());
}

function bulkDeprecateZero() {
    const zeros = appData.filter(c => c.usageCount === 0 && !c.deprecated);
    if (zeros.length === 0) return alert('No un-deprecated zero-usage components found.');
    let count = 0;
    zeros.forEach(comp => {
        deprecate(comp.resourceType, 'Zero usage bulk deprecation');
        count++;
    });
    alert('Deprecating ' + count + ' components...');
}

function manualDeprecate() {
    const rt = document.getElementById('dep-rt').value;
    const reason = document.getElementById('dep-reason').value;
    if (rt) deprecate(rt, reason || 'Manual deprecation');
}

function exportCsv() {
    window.location.href = '/bin/component-auditor/export';
}
