import { PreviewCard } from './components/PreviewCard.js';
import { Toast } from './components/Toast.js';

/**
 * Main application logic for the ad creation page.
 */
class AdCreatorApp {
    constructor() {
        this.form = document.getElementById('create-ad-form');
        this.preview = new PreviewCard('ad-preview-container');
        this.submitButton = document.getElementById('submit-btn');
        this.debounceTimeout = null;
        this.token = (localStorage.getItem('auth_token') || '').trim();
        this.apiBaseUrl = this.resolveApiBaseUrl();

        this.init();
    }

    init() {
        this.form.querySelectorAll('input, textarea').forEach((input) => {
            input.addEventListener('input', () => this.handleInputChange());
        });

        this.form.addEventListener('submit', (event) => this.handleSubmit(event));

        this.syncUiState();
        this.updatePreview();
    }

    resolveApiBaseUrl() {
        const stored = (localStorage.getItem('admin_api_base_url') || '').trim();
        if (stored) {
            return stored.replace(/\/+$/, '');
        }

        if (window.location.protocol === 'http:' || window.location.protocol === 'https:') {
            return window.location.origin.replace(/\/+$/, '');
        }

        return 'http://localhost:8080';
    }

    handleInputChange() {
        this.syncUiState();

        clearTimeout(this.debounceTimeout);
        this.debounceTimeout = setTimeout(() => {
            this.updatePreview();
        }, 120);
    }

    syncUiState() {
        const payload = this.serializeForm();
        document.getElementById('title-count').textContent = payload.title.length;
        document.getElementById('subtitle-count').textContent = payload.subtitle.length;
        document.getElementById('priority-value').textContent = String(payload.priority);
        document.getElementById('hex-value').textContent = payload.backgroundColor;
    }

    serializeForm() {
        const data = Object.fromEntries(new FormData(this.form).entries());
        const priorityValue = Number.parseInt(data.priority || '50', 10);

        return {
            title: (data.title || '').trim(),
            subtitle: (data.subtitle || '').trim(),
            ctaText: (data.ctaText || '').trim(),
            targetUrl: (data.targetUrl || '').trim(),
            imageUrl: (data.imageUrl || '').trim(),
            priority: Number.isNaN(priorityValue) ? 50 : priorityValue,
            backgroundColor: (data.backgroundColor || '#0EA5E9').toUpperCase(),
        };
    }

    updatePreview() {
        this.preview.update(this.serializeForm());
    }

    validate(payload) {
        if (!payload.title) {
            return 'Add a title before saving the advertisement.';
        }
        if (!payload.ctaText) {
            return 'Add CTA button text so users know what action to take.';
        }
        if (!this.isHttpsUrl(payload.targetUrl)) {
            return 'Target link must be a valid HTTPS URL.';
        }
        if (payload.imageUrl && !this.isHttpsUrl(payload.imageUrl)) {
            return 'Image URL must be a valid HTTPS URL.';
        }
        if (payload.priority < 0 || payload.priority > 100) {
            return 'Priority must stay between 0 and 100.';
        }
        if (!this.token) {
            return 'Admin auth token not found. Set localStorage.auth_token before publishing ads.';
        }
        return null;
    }

    isHttpsUrl(value) {
        try {
            return new URL(value).protocol === 'https:';
        } catch (error) {
            return false;
        }
    }

    async handleSubmit(event) {
        event.preventDefault();

        const payload = this.serializeForm();
        const validationError = this.validate(payload);
        if (validationError) {
            Toast.error(validationError);
            return;
        }

        this.setSubmitState(true);

        try {
            const response = await fetch(`${this.apiBaseUrl}/api/v1/admin/ads`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    Authorization: `Bearer ${this.token}`,
                },
                body: JSON.stringify(payload),
            });

            const responseBody = await this.parseJsonSafely(response);
            if (!response.ok) {
                const errorMessage = responseBody?.message || 'Failed to create ad. Check your admin session and API base URL.';
                Toast.error(errorMessage);
                return;
            }

            this.form.reset();
            this.syncUiState();
            this.updatePreview();
            Toast.success(`Advertisement "${payload.title}" created successfully.`);
        } catch (error) {
            console.error('Ad creation failed:', error);
            Toast.error('Network error. Check the backend URL and your internet connection.');
        } finally {
            this.setSubmitState(false);
        }
    }

    async parseJsonSafely(response) {
        const contentType = response.headers.get('content-type') || '';
        if (!contentType.includes('application/json')) {
            return null;
        }

        try {
            return await response.json();
        } catch (error) {
            return null;
        }
    }

    setSubmitState(isSubmitting) {
        const loader = this.submitButton.querySelector('.loader');
        const buttonText = this.submitButton.querySelector('.btn-text');

        this.submitButton.disabled = isSubmitting;
        loader.classList.toggle('hidden', !isSubmitting);
        buttonText.textContent = isSubmitting ? 'Saving...' : 'Save Advertisement';
    }
}

document.addEventListener('DOMContentLoaded', () => {
    window.app = new AdCreatorApp();
});
