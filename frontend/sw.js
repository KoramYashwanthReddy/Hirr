// HirrApp Service Worker for Browser Push Notifications (Module 25)

self.addEventListener('install', (event) => {
    self.skipWaiting();
});

self.addEventListener('activate', (event) => {
    event.waitUntil(self.clients.claim());
});

self.addEventListener('push', (event) => {
    let payload = {};
    if (event.data) {
        try {
            payload = event.data.json();
        } catch (e) {
            payload = { title: 'HirrApp Notification', body: event.data.text() };
        }
    }

    const title = payload.title || 'HirrApp Notification';
    const options = {
        body: payload.body || 'You have a new update in HirrApp.',
        icon: '/images/icons/icon-192.png',
        badge: '/images/icons/badge-72.png',
        tag: 'hyrrapp-notification-' + (payload.notificationId || 'latest'),
        renotify: true,
        data: {
            url: payload.url || '/app/user/notifications/',
            notificationId: payload.notificationId
        }
    };

    event.waitUntil(
        self.registration.showNotification(title, options)
    );
});

self.addEventListener('notificationclick', (event) => {
    event.notification.close();
    const targetUrl = (event.notification.data && event.notification.data.url)
        ? event.notification.data.url
        : '/app/user/notifications/';

    event.waitUntil(
        clients.matchAll({ type: 'window', includeUncontrolled: true }).then((clientList) => {
            for (let i = 0; i < clientList.length; i++) {
                const client = clientList[i];
                if (client.url.includes('/notifications') && 'focus' in client) {
                    return client.focus();
                }
            }
            if (clients.openWindow) {
                return clients.openWindow(targetUrl);
            }
        })
    );
});

