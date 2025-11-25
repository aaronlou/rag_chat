// API Base URL
const API_BASE = '';

// Tab Navigation
document.querySelectorAll('.nav-btn').forEach(btn => {
    btn.addEventListener('click', () => {
        // Update active button
        document.querySelectorAll('.nav-btn').forEach(b => b.classList.remove('active'));
        btn.classList.add('active');

        // Show corresponding tab
        const tabId = btn.dataset.tab + '-tab';
        document.querySelectorAll('.tab-content').forEach(t => t.classList.remove('active'));
        document.getElementById(tabId).classList.add('active');
    });
});

// Chat Functionality
const chatMessages = document.getElementById('chatMessages');
const chatInput = document.getElementById('chatInput');
const sendBtn = document.getElementById('sendBtn');

function addMessage(content, type = 'user') {
    const messageDiv = document.createElement('div');
    messageDiv.className = `message ${type}-message`;
    messageDiv.textContent = content;

    if (type === 'agent') {
        const meta = document.createElement('div');
        meta.className = 'message-meta';
        meta.textContent = new Date().toLocaleTimeString();
        messageDiv.appendChild(meta);
    }

    chatMessages.appendChild(messageDiv);
    chatMessages.scrollTop = chatMessages.scrollHeight;
}

async function sendMessage() {
    const query = chatInput.value.trim();
    if (!query) return;

    // Add user message
    addMessage(query, 'user');
    chatInput.value = '';

    // Show loading
    const loadingDiv = document.createElement('div');
    loadingDiv.className = 'message agent-message';
    loadingDiv.innerHTML = '<span class="loading"></span> Processing...';
    chatMessages.appendChild(loadingDiv);

    try {
        const response = await fetch(`${API_BASE}/api/chat/send`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ query })
        });

        const data = await response.json();

        // Remove loading
        chatMessages.removeChild(loadingDiv);

        // Add agent response
        addMessage(data.message, 'agent');

        // Show sources if available (knowledge base references)
        if (data.sources && data.sources.length > 0) {
            const sourcesDiv = document.createElement('div');
            sourcesDiv.className = 'sources-info';
            sourcesDiv.innerHTML = `
                <div style="margin-top: 10px; padding: 10px; background: #f0f7ff; border-left: 3px solid #1890ff; border-radius: 4px;">
                    <strong>📚 Sources:</strong>
                    <ul style="margin: 5px 0; padding-left: 20px;">
                        ${data.sources.map(s => `<li style="font-size: 0.9em;">${s}</li>`).join('')}
                    </ul>
                </div>
            `;
            chatMessages.appendChild(sourcesDiv);
        }

        // Show metadata if available
        if (data.involvedAgents && data.involvedAgents.length > 0) {
            const metaDiv = document.createElement('div');
            metaDiv.className = 'system-message';
            metaDiv.textContent = `Agents used: ${data.involvedAgents.join(', ')} | Time: ${data.executionTimeMs}ms`;
            chatMessages.appendChild(metaDiv);
        }

    } catch (error) {
        chatMessages.removeChild(loadingDiv);
        addMessage('Error: ' + error.message, 'system');
    }
}

sendBtn.addEventListener('click', sendMessage);
chatInput.addEventListener('keypress', (e) => {
    if (e.key === 'Enter') sendMessage();
});

// Uploaded files tracking
const uploadedFiles = {
    pdf: [],
    excel: []
};

// PDF Upload - Add to List
document.getElementById('uploadPdfBtn').addEventListener('click', () => {
    const fileInput = document.getElementById('pdfFile');
    const files = Array.from(fileInput.files);

    if (files.length === 0) {
        showResult('pdfResult', 'Please select at least one PDF file', 'error');
        return;
    }

    const ocrMode = document.getElementById('pdfOcrMode').value;
    const language = document.getElementById('pdfLanguage').value;

    for (const file of files) {
        const fileId = `pdf_${Date.now()}_${Math.random().toString(36).substr(2, 9)}`;

        // Add to tracking list with pending status
        addFileToList('pdf', {
            id: fileId,
            name: file.name,
            size: formatFileSize(file.size),
            status: 'pending',
            timestamp: new Date().toLocaleString(),
            file: file, // Store file object
            options: { ocrMode, language } // Store options
        });
    }

    showResult('pdfResult', `Added ${files.length} file(s) to list. Click "Parse" to process.`, 'success');
    fileInput.value = ''; // Clear file input
});

// Excel Upload - Add to List
document.getElementById('uploadExcelBtn').addEventListener('click', () => {
    const fileInput = document.getElementById('excelFile');
    const files = Array.from(fileInput.files);

    if (files.length === 0) {
        showResult('excelResult', 'Please select at least one Excel file', 'error');
        return;
    }

    const sheet = document.getElementById('excelSheet').value;
    const maxRows = document.getElementById('excelMaxRows').value;

    for (const file of files) {
        const fileId = `excel_${Date.now()}_${Math.random().toString(36).substr(2, 9)}`;

        // Add to tracking list with pending status
        addFileToList('excel', {
            id: fileId,
            name: file.name,
            size: formatFileSize(file.size),
            status: 'pending',
            timestamp: new Date().toLocaleString(),
            file: file, // Store file object
            options: { sheet, maxRows } // Store options
        });
    }

    showResult('excelResult', `Added ${files.length} file(s) to list. Click "Parse" to process.`, 'success');
    fileInput.value = ''; // Clear file input
});

// Parse Single File (STAGE 1: Parse to Markdown only)
window.parseFile = async function (fileType, fileId) {
    const fileEntry = uploadedFiles[fileType].find(f => f.id === fileId);
    if (!fileEntry || fileEntry.status !== 'pending') return;

    // Update status to processing
    updateFileStatus(fileType, fileId, 'processing');

    try {
        const formData = new FormData();
        formData.append('file', fileEntry.file);
        formData.append('documentId', fileId);

        let url = '';
        if (fileType === 'pdf') {
            // STAGE 1: Parse to Markdown (no vectorization)
            url = `${API_BASE}/api/pdf/parse-to-markdown`;
            formData.append('ocrMode', fileEntry.options.ocrMode);
            formData.append('language', fileEntry.options.language);
        } else {
            // STAGE 1: Parse to Text (no vectorization)
            url = `${API_BASE}/api/excel/parse-to-text`;
            if (fileEntry.options.sheet) formData.append('sheet', fileEntry.options.sheet);
            if (fileEntry.options.maxRows) formData.append('maxRows', fileEntry.options.maxRows);
        }

        const response = await fetch(url, {
            method: 'POST',
            body: formData
        });

        const data = await response.json();

        if (data.success) {
            // File is parsed and stored as Markdown, not vectorized yet
            updateFileStatus(fileType, fileId, 'parsed', data);
        } else {
            updateFileStatus(fileType, fileId, 'error', { error: data.error });
        }
    } catch (error) {
        updateFileStatus(fileType, fileId, 'error', { error: error.message });
    }
};

// STAGE 2: Vectorize an already-parsed document
window.vectorizeFile = async function (fileType, fileId) {
    const fileEntry = uploadedFiles[fileType].find(f => f.id === fileId);
    if (!fileEntry || fileEntry.status !== 'parsed') return;

    // Update status to vectorizing
    updateFileStatus(fileType, fileId, 'vectorizing');

    try {
        // Use the correct endpoint based on file type
        const endpoint = fileType === 'pdf' ? 'pdf' : 'excel';
        const response = await fetch(`${API_BASE}/api/${endpoint}/vectorize/${fileId}`, {
            method: 'POST'
        });

        const data = await response.json();

        if (data.success) {
            updateFileStatus(fileType, fileId, 'vectorized', data);
        } else {
            updateFileStatus(fileType, fileId, 'error', { error: data.error });
        }
    } catch (error) {
        updateFileStatus(fileType, fileId, 'error', { error: error.message });
    }
};

// Knowledge Base - Add Document
document.getElementById('addDocBtn').addEventListener('click', async () => {
    const docId = document.getElementById('docId').value.trim();
    const content = document.getElementById('docContent').value.trim();
    const metadataStr = document.getElementById('docMetadata').value.trim();

    if (!docId || !content) {
        showResult('docResult', 'Please provide document ID and content', 'error');
        return;
    }

    let metadata = {};
    if (metadataStr) {
        try {
            metadata = JSON.parse(metadataStr);
        } catch (e) {
            showResult('docResult', 'Invalid JSON in metadata', 'error');
            return;
        }
    }

    showResult('docResult', 'Adding document...', 'info');

    try {
        const response = await fetch(`${API_BASE}/api/knowledge/documents`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ documentId: docId, content, metadata })
        });

        const data = await response.json();
        showResult('docResult', `✅ ${data.message}`, 'success');

        // Clear form
        document.getElementById('docId').value = '';
        document.getElementById('docContent').value = '';
        document.getElementById('docMetadata').value = '';

    } catch (error) {
        showResult('docResult', `❌ Error: ${error.message}`, 'error');
    }
});

// Knowledge Base - Search
document.getElementById('searchBtn').addEventListener('click', async () => {
    const query = document.getElementById('searchQuery').value.trim();
    const topK = parseInt(document.getElementById('searchTopK').value) || 5;

    if (!query) {
        showResult('searchResult', 'Please enter a search query', 'error');
        return;
    }

    showResult('searchResult', 'Searching...', 'info');

    try {
        const response = await fetch(`${API_BASE}/api/knowledge/search`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ query, topK })
        });

        const data = await response.json();

        if (data.totalResults > 0) {
            let resultsHtml = `✅ Found ${data.totalResults} results:\n\n`;
            data.results.forEach((r, i) => {
                resultsHtml += `${i + 1}. Score: ${r.score.toFixed(4)}\n${r.content.substring(0, 200)}...\n\n`;
            });
            showResult('searchResult', resultsHtml, 'success');
        } else {
            showResult('searchResult', 'No results found', 'info');
        }

    } catch (error) {
        showResult('searchResult', `❌ Error: ${error.message}`, 'error');
    }
});

// Tool Testing Functions
async function testCalculator() {
    const expression = document.getElementById('calcExpression').value.trim();
    if (!expression) return;

    try {
        const response = await fetch(`${API_BASE}/api/chat/send`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ query: `Calculate: ${expression}` })
        });

        const data = await response.json();
        showResult('calcResult', data.message, 'success');
    } catch (error) {
        showResult('calcResult', `Error: ${error.message}`, 'error');
    }
}

async function testDateTime() {
    const format = document.getElementById('dateFormat').value.trim();
    const query = format ? `What is the current date and time in format ${format}?` : 'What is the current date and time?';

    try {
        const response = await fetch(`${API_BASE}/api/chat/send`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ query })
        });

        const data = await response.json();
        showResult('dateResult', data.message, 'success');
    } catch (error) {
        showResult('dateResult', `Error: ${error.message}`, 'error');
    }
}

async function testPdfParser() {
    const filePath = document.getElementById('pdfPath').value.trim();
    if (!filePath) return;

    showResult('pdfTestResult', 'Parsing...', 'info');

    try {
        const response = await fetch(`${API_BASE}/api/pdf/parse`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ filePath, ocrMode: 'auto', language: 'eng' })
        });

        const data = await response.json();

        if (data.success) {
            const preview = data.text.substring(0, 500);
            showResult('pdfTestResult',
                `✅ Success!
Pages: ${data.metadata.page_count}
Text length: ${data.text.length}
Preview:
${preview}...`,
                'success');
        } else {
            showResult('pdfTestResult', `❌ ${data.error}`, 'error');
        }
    } catch (error) {
        showResult('pdfTestResult', `❌ ${error.message}`, 'error');
    }
}

async function testExcelParser() {
    const filePath = document.getElementById('excelPath').value.trim();
    if (!filePath) return;

    showResult('excelTestResult', 'Parsing...', 'info');

    try {
        const response = await fetch(`${API_BASE}/api/excel/parse`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ filePath, outputFormat: 'text' })
        });

        const data = await response.json();

        if (data.success) {
            const sheets = Object.keys(data.data);
            const preview = data.data[sheets[0]].substring(0, 500);
            showResult('excelTestResult',
                `✅ Success!
Sheets: ${data.metadata.sheet_count} (${data.metadata.sheet_names.join(', ')})
Total rows: ${data.metadata.total_rows}
Preview:
${preview}...`,
                'success');
        } else {
            showResult('excelTestResult', `❌ ${data.error}`, 'error');
        }
    } catch (error) {
        showResult('excelTestResult', `❌ ${error.message}`, 'error');
    }
}

// Helper function to show results
function showResult(elementId, message, type = 'info') {
    const element = document.getElementById(elementId);
    element.className = `result-area show ${type}`;
    element.innerHTML = `<pre>${message}</pre>`;
}

// Helper: Add file to uploaded list
function addFileToList(fileType, fileInfo) {
    uploadedFiles[fileType].push(fileInfo);
    renderUploadedList(fileType);
}

// Helper: Update file status
function updateFileStatus(fileType, fileId, status, data) {
    const file = uploadedFiles[fileType].find(f => f.id === fileId);
    if (file) {
        file.status = status;
        file.data = data;
        renderUploadedList(fileType);
    }
}

// Helper: Render uploaded files list
function renderUploadedList(fileType) {
    const listElementId = fileType === 'pdf' ? 'pdfUploadedList' : 'excelUploadedList';
    const listElement = document.getElementById(listElementId);
    const files = uploadedFiles[fileType];

    if (files.length === 0) {
        listElement.classList.remove('show');
        return;
    }

    listElement.classList.add('show');

    let html = '<h3>📁 Uploaded Files</h3>';

    // Show in reverse order (newest first)
    files.slice().reverse().forEach(file => {
        const statusClass = file.status;
        let statusText = '';
        let actionHtml = '';

        if (file.status === 'pending') {
            statusText = '⏳ Pending';
            actionHtml = `<button class="btn-sm" onclick="parseFile('${fileType}', '${file.id}')" style="margin-left: 10px; padding: 4px 8px; cursor: pointer;">Parse</button>`;
        } else if (file.status === 'processing') {
            statusText = '🔄 Parsing...';
        } else if (file.status === 'parsed') {
            statusText = '📝 Parsed (MD)';
            actionHtml = `<button class="btn-sm" onclick="vectorizeFile('${fileType}', '${file.id}')" style="margin-left: 10px; padding: 4px 8px; cursor: pointer; background: #28a745;">Vectorize</button>`;
        } else if (file.status === 'vectorizing') {
            statusText = '🔄 Vectorizing...';
        } else if (file.status === 'vectorized') {
            statusText = '✅ Vectorized';
        } else if (file.status === 'success') {
            statusText = '✅ Success';
        } else {
            statusText = '❌ Failed';
        }

        let metaInfo = `${file.size} • ${file.timestamp}`;
        if (file.data && (file.status === 'parsed' || file.status === 'vectorized' || file.status === 'success')) {
            metaInfo += ` • ${file.data.contentLength || file.data.textLength} chars`;
        }
        if (file.data && file.status === 'error') {
            metaInfo += ` • Error: ${file.data.error}`;
        }

        html += `
            <div class="file-item">
                <div class="file-item-info">
                    <div class="file-item-name">${file.name}</div>
                    <div class="file-item-meta">${metaInfo}</div>
                </div>
                <div class="file-item-actions" style="display: flex; align-items: center;">
                    <span class="file-item-status ${statusClass}">${statusText}</span>
                    ${actionHtml}
                </div>
            </div>
        `;
    });

    listElement.innerHTML = html;
}

// Helper: Format file size
function formatFileSize(bytes) {
    if (bytes === 0) return '0 Bytes';
    const k = 1024;
    const sizes = ['Bytes', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return Math.round(bytes / Math.pow(k, i) * 100) / 100 + ' ' + sizes[i];
}

// Health check on load
window.addEventListener('load', async () => {
    try {
        const response = await fetch(`${API_BASE}/api/chat/health`);
        const text = await response.text();
        console.log('Backend health:', text);
    } catch (error) {
        console.error('Backend not reachable:', error);
        addMessage('⚠️ Warning: Backend server not reachable. Please start the Spring Boot application.', 'system');
    }
});
