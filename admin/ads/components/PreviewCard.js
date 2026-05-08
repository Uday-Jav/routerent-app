/**
 * PreviewCard Component
 * Securely renders the live ad preview using textContent.
 */
export class PreviewCard {
    constructor(containerId) {
        this.container = document.getElementById(containerId);
        this.render();
    }

    render() {
        // Create the card structure
        const card = document.createElement('div');
        card.className = 'ad-card';
        card.id = 'live-ad-card';

        const bg = document.createElement('div');
        bg.className = 'ad-card-bg';
        bg.id = 'card-bg';

        const overlay = document.createElement('div');
        overlay.className = 'ad-card-overlay';

        const content = document.createElement('div');
        content.className = 'ad-card-content';

        const title = document.createElement('h2');
        title.id = 'preview-title';
        title.textContent = 'Ad Title Preview';

        const subtitle = document.createElement('p');
        subtitle.id = 'preview-subtitle';
        subtitle.textContent = 'Your subtitle will appear here';

        const cta = document.createElement('span');
        cta.className = 'cta-btn';
        cta.id = 'preview-cta';
        cta.textContent = 'Learn More';

        content.appendChild(title);
        content.appendChild(subtitle);
        content.appendChild(cta);

        card.appendChild(bg);
        card.appendChild(overlay);
        card.appendChild(content);

        this.container.innerHTML = ''; // Safe here as we're just clearing then appending nodes
        this.container.appendChild(card);
    }

    update(data) {
        const titleEl = document.getElementById('preview-title');
        const subtitleEl = document.getElementById('preview-subtitle');
        const ctaEl = document.getElementById('preview-cta');
        const cardEl = document.getElementById('live-ad-card');
        const bgEl = document.getElementById('card-bg');

        if (titleEl) titleEl.textContent = data.title || 'Ad Title Preview';
        if (subtitleEl) subtitleEl.textContent = data.subtitle || 'Your subtitle will appear here';
        if (ctaEl) ctaEl.textContent = data.ctaText || 'Learn More';

        // Update styling
        if (cardEl && data.backgroundColor) {
            // Apply custom background color as a base
            cardEl.style.backgroundColor = data.backgroundColor;
            // Add a glow effect based on the color
            cardEl.style.boxShadow = `0 25px 50px -12px rgba(0, 0, 0, 0.5), 0 0 40px ${data.backgroundColor}44`;
        }

        // Handle Image Proxy
        if (bgEl) {
            if (data.imageUrl && data.imageUrl.startsWith('https://')) {
                const proxyUrl = `/api/v1/proxy/image?url=${encodeURIComponent(data.imageUrl)}`;
                bgEl.style.backgroundImage = `url('${proxyUrl}')`;
                bgEl.style.opacity = '0.6';
            } else {
                bgEl.style.backgroundImage = 'none';
                bgEl.style.opacity = '0';
            }
        }
    }
}
