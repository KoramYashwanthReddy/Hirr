import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { tasksApi } from './tasks.api.js';

let taskList = [];

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadTasks();
    setupEventListeners();
});

async function loadTasks() {
    taskList = await tasksApi.getTasks();
    renderTasks();
}

function renderTasks() {
    const container = document.getElementById('tasks-list-container');
    if (!container) return;

    if (!taskList.length) {
        container.innerHTML = `<div class="rc-card" style="text-align:center; padding:36px; color:#64748B;">No pending recruitment tasks. 🎉</div>`;
        return;
    }

    container.innerHTML = taskList.map(t => `
        <div class="rc-task-item">
            <div style="display:flex; align-items:center; gap:12px;">
                <input type="checkbox" ${t.status === 'Completed' ? 'checked' : ''} class="chk-task-complete" data-id="${t.id}">
                <div>
                    <h4 style="font-size:0.95rem; font-weight:700; color:#0F172A; margin:0; ${t.status === 'Completed' ? 'text-decoration:line-through; color:#94A3B8;' : ''}">${t.title}</h4>
                    <p style="font-size:0.78rem; color:#64748B; margin-top:2px;">Candidate: <strong>${t.candidate || 'N/A'}</strong> • Due: ${t.dueDate}</p>
                </div>
            </div>
            <div style="display:flex; align-items:center; gap:10px;">
                <span class="rc-status-pill ${t.priority === 'Critical' ? 'red' : (t.priority === 'High' ? 'amber' : 'blue')}">${t.priority} Priority</span>
                ${t.actionUrl ? `<a href="${t.actionUrl}" class="rc-btn-sm rc-btn-secondary" style="padding:4px 10px; font-size:0.75rem; text-decoration:none;">Open →</a>` : ''}
            </div>
        </div>
    `).join('');

    document.querySelectorAll('.chk-task-complete').forEach(chk => {
        chk.addEventListener('change', async (e) => {
            const id = e.target.getAttribute('data-id');
            await tasksApi.toggleComplete(id);
            const task = taskList.find(x => x.id === id);
            if (task) task.status = e.target.checked ? 'Completed' : 'In Progress';
            renderTasks();
        });
    });
}

function setupEventListeners() {
    const modal = document.getElementById('modal-create-task');
    document.getElementById('btn-open-create-task')?.addEventListener('click', () => {
        if (modal) modal.style.display = 'flex';
    });

    document.getElementById('btn-close-create-task')?.addEventListener('click', () => {
        if (modal) modal.style.display = 'none';
    });

    document.getElementById('form-create-task')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const newTask = {
            title: document.getElementById('task-title').value,
            candidate: document.getElementById('task-cand').value,
            priority: document.getElementById('task-priority').value,
            dueDate: 'Today',
            status: 'Todo'
        };

        const res = await tasksApi.createTask(newTask);
        taskList.unshift(res);
        if (modal) modal.style.display = 'none';
        renderTasks();
    });
}
