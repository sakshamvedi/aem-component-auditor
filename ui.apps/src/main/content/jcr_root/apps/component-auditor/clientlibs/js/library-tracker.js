/* Tab 5: Library Tracker JS */

document.addEventListener('DOMContentLoaded', () => {
    // Inject Tab 5 into the main Component Auditor tabs if it exists
    const mainTabsContainer = document.querySelector('.tabs');
    if (mainTabsContainer && !document.querySelector('#tab-library-tracker')) {
        const newTab = document.createElement('button');
        newTab.className = 'tab-link';
        newTab.id = 'tab-library-tracker';
        newTab.innerText = 'Library Tracker';
        newTab.onclick = (e) => showMainTab('library-tracker', e);

        // Insert it right before the export button
        const exportBtn = mainTabsContainer.querySelector('.export-btn');
        if (exportBtn) {
            mainTabsContainer.insertBefore(newTab, exportBtn);
        } else {
            mainTabsContainer.appendChild(newTab);
        }

        const newTabContent = document.createElement('div');
        newTabContent.className = 'tab-content';
        newTabContent.id = 'library-tracker';
        newTabContent.style.display = 'none';
        newTabContent.innerHTML = renderLibraryTrackerMarkup();

        const mainContentContainer = document.querySelector('.auditor-app');
        if (mainContentContainer) {
            mainContentContainer.appendChild(newTabContent);
        }

        initLibraryTracker();
    }
});

function renderLibraryTrackerMarkup() {
    return `
        <div class="library-tracker-container">
            <h2>Library Tracker</h2>
            <div class="library-tabs">
                <div class="library-tab active" data-target="registry">Library Registry</div>
                <div class="library-tab" data-target="cves">CVE Report</div>
                <div class="library-tab" data-target="compliance">Compliance Export</div>
            </div>

            <!-- SubTab A: Registry -->
            <div id="subtab-registry" class="library-subtab-content active">
                <table class="library-table" id="table-registry">
                    <thead>
                        <tr>
                            <th>Library</th>
                            <th>Version</th>
                            <th>Latest</th>
                            <th>License</th>
                            <th>License Risk</th>
                            <th>CVEs</th>
                            <th>Component</th>
                            <th>Last Scanned</th>
                            <th>Actions</th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr><td colspan="9">Loading libraries...</td></tr>
                    </tbody>
                </table>
            </div>

            <!-- SubTab B: CVE Report -->
            <div id="subtab-cves" class="library-subtab-content">
                <div class="summary-bar" id="cve-summary-bar">Loading CVE data...</div>
                <div id="cve-accordion-container" style="margin-top: 20px;"></div>
            </div>

            <!-- SubTab C: Compliance Export -->
            <div id="subtab-compliance" class="library-subtab-content">
                <div class="summary-stats" id="compliance-stats">
                    <div class="stat-card">
                        <div class="stat-value" id="stat-total">-</div>
                        <div class="stat-label">Total Libraries</div>
                    </div>
                    <div class="stat-card" style="border-top: 4px solid #d32f2f;">
                        <div class="stat-value" id="stat-vuln">-</div>
                        <div class="stat-label">Vulnerable</div>
                    </div>
                    <div class="stat-card" style="border-top: 4px solid #fbc02d;">
                        <div class="stat-value" id="stat-license">-</div>
                        <div class="stat-label">License Risks</div>
                    </div>
                </div>
                
                <div style="margin-top: 30px;">
                    <p>Last Scan: <span id="last-scan-time">Unknown</span></p>
                    <button class="btn-action btn-primary" onclick="triggerLibraryRescan()">Run Fresh Scan</button>
                    <button class="btn-action" onclick="exportLibraries('csv')">Export CSV</button>
                    <button class="btn-action" onclick="exportLibraries('json')">Export JSON</button>
                </div>
            </div>
        </div>
    `;
}

function initLibraryTracker() {
    // Setup tab switching
    const tabs = document.querySelectorAll('.library-tab');
    tabs.forEach(tab => {
        tab.addEventListener('click', (e) => {
            tabs.forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.library-subtab-content').forEach(c => c.classList.remove('active'));

            e.target.classList.add('active');
            document.getElementById('subtab-' + e.target.getAttribute('data-target')).classList.add('active');
        });
    });

    // Initial data load
    fetchLibraryData();
}

let libraryDataCache = null;

async function fetchLibraryData(forceRescan = false) {
    try {
        const url = '/bin/component-auditor/libraries' + (forceRescan ? '?rescan=true' : '');
        const res = await fetch(url);
        if (!res.ok) throw new Error("HTTP " + res.status);
        libraryDataCache = await res.json();

        renderRegistryTable();
        updateComplianceStats();
        fetchCveReport(); // separate endpoint for sub-tab B

        if (libraryDataCache.length > 0 && libraryDataCache[0].lastScanned) {
            document.getElementById('last-scan-time').innerText = libraryDataCache[0].lastScanned;
        }

        if (forceRescan) {
            alert("Rescan complete!");
        }

    } catch (e) {
        console.error("Error fetching library data:", e);
        document.querySelector('#table-registry tbody').innerHTML = `<tr><td colspan="9">Error loading data.</td></tr>`;
    }
}

async function fetchCveReport() {
    try {
        const res = await fetch('/bin/component-auditor/cve-report');
        if (!res.ok) throw new Error("HTTP " + res.status);
        const report = await res.json();
        renderCveReport(report);
    } catch (e) {
        console.error("Error fetching CVE report:", e);
    }
}

function renderRegistryTable() {
    const tbody = document.querySelector('#table-registry tbody');
    if (!libraryDataCache || libraryDataCache.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9">No libraries found.</td></tr>`;
        return;
    }

    tbody.innerHTML = '';

    libraryDataCache.forEach(lib => {
        const cveCount = lib.cves ? lib.cves.length : 0;
        let rowStatusBadge = '<span class="badge badge-clean">CLEAN</span>';

        if (cveCount > 0) {
            rowStatusBadge = '<span class="badge badge-vulnerable">VULNERABLE</span>';
        } else if (lib.outdated) {
            rowStatusBadge = '<span class="badge badge-outdated">OUTDATED</span>';
        } else if (lib.licenseRisk) {
            rowStatusBadge = '<span class="badge badge-license-risk">LICENSE RISK</span>';
        }

        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><strong>${lib.libraryName}</strong><br>${rowStatusBadge}</td>
            <td>${lib.detectedVersion}</td>
            <td>${lib.latestVersion || '-'}</td>
            <td>${lib.licenseType || 'Unknown'}</td>
            <td>${lib.licenseRisk ? '⚠️ Yes' : 'No'}</td>
            <td>${cveCount > 0 ? `<span style="color:red;font-weight:bold">${cveCount}</span>` : '0'}</td>
            <td><code>${lib.componentResourceType || '-'}</code></td>
            <td>${lib.lastScanned ? lib.lastScanned.substring(0, 10) : '-'}</td>
            <td>
                ${cveCount > 0 ? `<button class="btn-action" onclick="viewCves('${lib.libraryName}')">View CVEs</button>` : ''}
                <button class="btn-action">Ignore</button>
            </td>
        `;
        tbody.appendChild(tr);
    });
}

function renderCveReport(report) {
    const summaryBar = document.getElementById('cve-summary-bar');
    const container = document.getElementById('cve-accordion-container');

    if (!report || !report.summary) {
        summaryBar.innerHTML = 'No CVE data available.';
        return;
    }

    summaryBar.innerHTML = `
        <strong>Total CVEs: ${report.summary.total}</strong> &nbsp; | &nbsp;
        <span class="badge badge-critical">CRITICAL: ${report.summary.CRITICAL}</span>
        <span class="badge badge-high">HIGH: ${report.summary.HIGH}</span>
        <span class="badge badge-medium">MEDIUM: ${report.summary.MEDIUM}</span>
        <span class="badge badge-low">LOW: ${report.summary.LOW}</span>
    `;

    container.innerHTML = '';

    const severities = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'];

    severities.forEach(sev => {
        const cves = report.cves[sev] || [];
        if (cves.length === 0) return;

        const group = document.createElement('div');
        group.className = 'cve-group';

        group.innerHTML = `
            <div class="cve-group-header" onclick="this.nextElementSibling.classList.toggle('active')">
                <span>▶ ${sev} (${cves.length})</span>
            </div>
            <div class="cve-group-content">
                ${cves.map(cve => `
                    <div class="cve-card">
                        <div class="cve-card-header">
                            <a href="${cve.referenceUrl || 'https://nvd.nist.gov/vuln/detail/' + cve.cveId}" class="cve-card-title" target="_blank">${cve.cveId}</a>
                            <span>| ${cve.library} |</span>
                            <span class="badge badge-${sev.toLowerCase()}">Score: ${cve.score}</span>
                        </div>
                        <p style="margin: 5px 0; font-size: 13px;">${cve.description}</p>
                        <div style="font-size: 12px; color: #666;">
                            Fix: upgrade to <strong>${cve.fixedInVersion || 'Unknown'}</strong> &nbsp;|&nbsp; Component: <code>${cve.component}</code>
                        </div>
                    </div>
                `).join('')}
            </div>
        `;
        container.appendChild(group);
    });
}

function updateComplianceStats() {
    if (!libraryDataCache) return;

    let vuln = 0;
    let license = 0;

    libraryDataCache.forEach(lib => {
        if (lib.cves && lib.cves.length > 0) vuln++;
        if (lib.licenseRisk) license++;
    });

    document.getElementById('stat-total').innerText = libraryDataCache.length;
    document.getElementById('stat-vuln').innerText = vuln;
    document.getElementById('stat-license').innerText = license;
}

function triggerLibraryRescan() {
    document.querySelector('#table-registry tbody').innerHTML = `<tr><td colspan="9">Scanning libraries, please wait...</td></tr>`;
    fetchLibraryData(true);
}

function exportLibraries(format) {
    window.location.href = '/bin/component-auditor/library-export?format=' + format;
}

function viewCves(libraryName) {
    document.querySelector('.library-tab[data-target="cves"]').click();
}

function showMainTab(tabId, event) {
    document.querySelectorAll('.tab-content').forEach(el => el.style.display = 'none');
    document.querySelectorAll('.tab-link').forEach(el => el.classList.remove('active'));

    document.getElementById(tabId).style.display = 'block';
    if (event && event.currentTarget) {
        event.currentTarget.classList.add('active');
    } else {
        document.getElementById('tab-' + tabId).classList.add('active');
    }
}
