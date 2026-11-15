/**
 * HirrApp Module 111: Automated CI/CD Pipelines & Independent Service Deployment API Client
 */

const BASE_URL = '/api/v1/support/delivery';

export async function fetchCatalog() {
    const res = await fetch(`${BASE_URL}/catalog`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch delivery catalog: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchDashboardSummary() {
    const res = await fetch(`${BASE_URL}/dashboard/summary`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch dashboard summary: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchPipelines() {
    const res = await fetch(`${BASE_URL}/pipelines`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch pipelines: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchPipeline(pipelineId) {
    const res = await fetch(`${BASE_URL}/pipelines/${pipelineId}`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch pipeline: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function createPipeline(pipelineData) {
    const res = await fetch(`${BASE_URL}/pipelines`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(pipelineData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to create pipeline: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function updatePipeline(pipelineId, pipelineData) {
    const res = await fetch(`${BASE_URL}/pipelines/${pipelineId}`, {
        method: 'PUT',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(pipelineData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to update pipeline: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchArtifacts(targetBranch) {
    const url = targetBranch ? `${BASE_URL}/artifacts?targetBranch=${encodeURIComponent(targetBranch)}` : `${BASE_URL}/artifacts`;
    const res = await fetch(url, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch artifacts: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function registerArtifact(artifactData) {
    const res = await fetch(`${BASE_URL}/artifacts`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(artifactData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to register artifact: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchDeployments(environment, pipelineId) {
    let url = `${BASE_URL}/deployments`;
    const params = [];
    if (environment) params.push(`environment=${encodeURIComponent(environment)}`);
    if (pipelineId) params.push(`pipelineId=${encodeURIComponent(pipelineId)}`);
    if (params.length > 0) url += `?${params.join('&')}`;

    const res = await fetch(url, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch deployments: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function triggerDeployment(triggerData) {
    const res = await fetch(`${BASE_URL}/deployments/trigger`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(triggerData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to trigger deployment: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function approveDeployment(deploymentId, approvalData) {
    const res = await fetch(`${BASE_URL}/deployments/${deploymentId}/approve`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(approvalData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to record deployment approval: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function triggerRollback(rollbackData) {
    const res = await fetch(`${BASE_URL}/deployments/rollback`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(rollbackData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to trigger rollback: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchVerifications(deploymentId) {
    const res = await fetch(`${BASE_URL}/deployments/${deploymentId}/verifications`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch verifications: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

