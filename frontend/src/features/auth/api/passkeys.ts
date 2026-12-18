import { authFetch, getBrowserAccessToken } from '../../../core/auth/session';
import type { AuthApiResponse, LoginResponseData } from '../types/auth.types';

type Ceremony = { id: string; publicKey: PublicKeyCredentialCreationOptionsJSON & PublicKeyCredentialRequestOptionsJSON };

async function post<T>(path: string, body: unknown, login = false) {
  const token = login ? null : getBrowserAccessToken();
  const send = login ? fetch : authFetch;
  const response = await send('/api/auth/2fa/' + path, {
    method: 'POST', credentials: 'same-origin',
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: 'Bearer ' + token } : {}) },
    body: JSON.stringify(body),
  });
  const result: AuthApiResponse<T> = await response.json();
  if (!response.ok || !result.success) throw new Error(result.message || 'Start verification again.');
  return result.data;
}

async function perform(options: Ceremony | undefined, create = false) {
  if (!options || !window.isSecureContext || !window.PublicKeyCredential?.parseRequestOptionsFromJSON)
    throw new Error('Use a browser with passkey support over HTTPS.');
  const credential = create
    ? await navigator.credentials.create({ publicKey: PublicKeyCredential.parseCreationOptionsFromJSON(options.publicKey) })
    : await navigator.credentials.get({ publicKey: PublicKeyCredential.parseRequestOptionsFromJSON(options.publicKey) });
  if (!(credential instanceof PublicKeyCredential)) throw new Error('Verification cancelled.');
  return { id: options.id, credential: credential.toJSON() };
}

export async function loginPasskey(tempToken: string) {
  const proof = await perform(await post<Ceremony>('passkey/options', { tempToken }, true));
  return post<LoginResponseData>('passkey/verify', { tempToken, ...proof }, true);
}

export async function stepUp(action: string, key: boolean, code: string) {
  if (!key) return { code };
  return perform(await post<Ceremony>('step-up/options?action=' + encodeURIComponent(action), {}));
}

export async function enrollPasskey(password: string, proof: unknown) {
  const result = await post<Ceremony>('authenticators/passkey/options', { password, proof });
  await post<void>('authenticators/passkey/verify', await perform(result, true));
}

export async function passwordProof(action = 'password') {
  const token = getBrowserAccessToken();
  const response = await authFetch('/api/auth/2fa/authenticators', {
    headers: token ? { Authorization: 'Bearer ' + token } : {},
  });
  // Disabled storage returns 503. The password endpoint enforces proof independently.
  if (!response.ok) return undefined;
  const list: AuthApiResponse<Array<{ status: string; factorType: string }>> = await response.json();
  const active = list.data?.filter(item => item.status === 'ACTIVE') || [];
  if (active.some(item => item.factorType === 'WEBAUTHN')) return stepUp(action, true, '');
  if (!active.length) return undefined;
  const dialog = document.createElement('dialog');
  dialog.className = 'm-auto rounded-xl p-6 shadow-lg';
  const form = document.createElement('form');
  form.method = 'dialog';
  const label = document.createElement('label');
  label.textContent = 'Current authenticator code ';
  const input = document.createElement('input');
  input.autocomplete = 'one-time-code';
  input.inputMode = 'numeric';
  input.required = true;
  input.pattern = '[0-9]{6}';
  input.className = 'rounded border p-2';
  label.append(input);
  const confirm = document.createElement('button');
  confirm.textContent = 'Confirm';
  confirm.className = 'mx-3 p-2 text-blue-700';
  confirm.value = 'ok';
  const cancel = document.createElement('button');
  cancel.textContent = 'Cancel';
  cancel.formNoValidate = true;
  form.append(label, confirm, cancel);
  dialog.append(form);
  document.body.append(dialog);
  try {
    await new Promise<void>(resolve => {
      dialog.onclose = () => resolve();
      dialog.showModal();
    });
    if (dialog.returnValue !== 'ok') throw new Error('Password change cancelled.');
    return { code: input.value };
  } finally { dialog.remove(); }
}
