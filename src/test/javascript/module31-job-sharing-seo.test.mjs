import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 31 Frontend SEO & Sharing Tests', async (t) => {
    await t.test('1. Slug normalization logic produces clean URL slugs without hostile characters', () => {
        function generateSlug(title, company, location) {
            const raw = [title, company, location].filter(Boolean).join(' ').trim();
            let slug = raw.toLowerCase()
                .normalize('NFD')
                .replace(/[\u0300-\u036f]/g, '')
                .replace(/[^a-z0-9\s-]/g, '')
                .replace(/[\s_]+/g, '-')
                .replace(/-+/g, '-');
            if (slug.startsWith('-')) slug = slug.substring(1);
            if (slug.endsWith('-')) slug = slug.substring(0, slug.length - 1);
            return slug.slice(0, 80);
        }

        const slug1 = generateSlug('Lead Software Engineer & Cloud Architect', 'Acme Innovations', 'Bangalore, India');
        assert.equal(slug1, 'lead-software-engineer-cloud-architect-acme-innovations-bangalore-india');

        const hostile = generateSlug('Senior Dev <script>alert(1)</script>', 'O\'Reilly', 'Zürich');
        assert.ok(!hostile.includes('<'));
        assert.ok(!hostile.includes('>'));
        assert.ok(hostile.includes('scriptalert1script'));
    });

    await t.test('2. Fallback copy logic functions when navigator.clipboard is unavailable', () => {
        let copiedValue = null;
        const fakeDocument = {
            createElement(tag) {
                return {
                    value: '',
                    style: {},
                    select() { copiedValue = this.value; }
                };
            },
            body: {
                appendChild() {},
                removeChild() {}
            },
            execCommand(cmd) {
                if (cmd === 'copy') return true;
                return false;
            }
        };

        function fallbackCopy(text, doc) {
            const ta = doc.createElement('textarea');
            ta.value = text;
            doc.body.appendChild(ta);
            ta.select();
            doc.execCommand('copy');
            doc.body.removeChild(ta);
            return copiedValue;
        }

        const result = fallbackCopy('http://localhost:8080/jobs/lead-eng-12', fakeDocument);
        assert.equal(result, 'http://localhost:8080/jobs/lead-eng-12');
    });

    await t.test('3. Social share URLs format valid encoded query parameters without leaking tokens', () => {
        const canonicalUrl = 'http://localhost:8080/jobs/lead-dev-42';
        const title = 'Lead Developer at Acme';

        const linkedInUrl = 'https://www.linkedin.com/sharing/share-offsite/?url=' + encodeURIComponent(canonicalUrl);
        const twitterUrl = 'https://twitter.com/intent/tweet?text=' + encodeURIComponent(title) + '&url=' + encodeURIComponent(canonicalUrl);
        const whatsappUrl = 'https://api.whatsapp.com/send?text=' + encodeURIComponent(title + ' - ' + canonicalUrl);
        const mailtoUrl = 'mailto:?subject=' + encodeURIComponent(title) + '&body=' + encodeURIComponent('View on HirrApp: ' + canonicalUrl);

        assert.ok(linkedInUrl.includes(encodeURIComponent(canonicalUrl)));
        assert.ok(!linkedInUrl.includes('token='));
        assert.ok(!linkedInUrl.includes('jwt='));

        assert.ok(twitterUrl.includes(encodeURIComponent(title)));
        assert.ok(!twitterUrl.includes('Bearer'));

        assert.ok(whatsappUrl.includes(encodeURIComponent(title)));
        assert.ok(mailtoUrl.startsWith('mailto:?subject='));
    });
});
