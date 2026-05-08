/**
 * Toast Notification Component
 */
export class Toast {
    static success(message) {
        this.show(message, 'success', 'ph-check-circle');
    }

    static error(message) {
        this.show(message, 'error', 'ph-warning-circle');
    }

    static show(message, type, icon) {
        const container = document.getElementById('toast-container');
        if (!container) return;

        const toast = document.createElement('div');
        toast.className = `toast ${type}`;
        toast.setAttribute('role', type === 'error' ? 'alert' : 'status');
        toast.setAttribute('aria-live', type === 'error' ? 'assertive' : 'polite');

        const iconEl = document.createElement('i');
        iconEl.className = `ph ${icon}`;

        const text = document.createElement('span');
        text.textContent = message;

        toast.appendChild(iconEl);
        toast.appendChild(text);
        container.appendChild(toast);

        // Auto remove after 5 seconds
        setTimeout(() => {
            toast.style.animation = 'fadeOut 0.3s forwards ease-in';
            setTimeout(() => toast.remove(), 300);
        }, 5000);
    }
}
