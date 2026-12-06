document.addEventListener('DOMContentLoaded', () => {
    const courtForm = document.getElementById('formCancha');
    const courtModalEl = document.getElementById('modalCancha');
    const disableModalEl = document.getElementById('modalConfirmarDeshabilitar');
    const confirmDisableForm = document.getElementById('formConfirmarDeshabilitar');

    let courtModal = null;
    let disableModal = null;

    // Los mensajes de edición sobreviven la recarga que realiza el formulario AJAX.
    const savedNotice = sessionStorage.getItem('admin-canchas-notice');
    if (savedNotice) {
        sessionStorage.removeItem('admin-canchas-notice');
        const notice = document.createElement('div');
        notice.className = 'alert-toast alert-toast--floating alert-toast--success';
        notice.setAttribute('role', 'status');
        notice.setAttribute('aria-live', 'polite');
        notice.innerHTML = '<i class="bi bi-check-circle" aria-hidden="true"></i>';
        const message = document.createElement('span');
        message.textContent = savedNotice;
        notice.appendChild(message);
        const topbar = document.querySelector('.dashboard-topbar');
        (topbar || document.querySelector('.dashboard-main')).insertAdjacentElement('afterend', notice);
    }

    document.querySelectorAll('.alert-toast--floating').forEach(notice => {
        requestAnimationFrame(() => notice.classList.add('alert-toast--show'));
        window.setTimeout(() => {
            notice.classList.remove('alert-toast--show');
            window.setTimeout(() => notice.remove(), 300);
        }, 4000);
    });

    if (courtModalEl && typeof bootstrap !== 'undefined') {
        courtModal = new bootstrap.Modal(courtModalEl);
    }
    if (disableModalEl && typeof bootstrap !== 'undefined') {
        disableModal = new bootstrap.Modal(disableModalEl);
    }

    if (courtForm && typeof enviarFormularioAjax === 'function') {
        enviarFormularioAjax(courtForm, 'Cancha actualizada correctamente.', data => {
            sessionStorage.setItem('admin-canchas-notice', data.mensaje || 'Cancha editada correctamente.');
            window.location.reload();
        });
    }

    // Modal Edit Price
    document.querySelectorAll('.btn-editar-cancha').forEach(btn => {
        btn.addEventListener('click', () => {
            const data = btn.dataset;
            if (courtForm) {
                courtForm.action = `/admin/canchas/${data.id}/editar`;
                if (typeof limpiarErroresFormulario === 'function') {
                    limpiarErroresFormulario(courtForm);
                }
            }
            const nameInput = document.getElementById('canchaNombre');
            const typeInput = document.getElementById('canchaTipoTexto');
            const priceInput = document.getElementById('canchaPrecio');
            const descInput = document.getElementById('canchaDescripcion');

            if (nameInput) nameInput.value = data.nombre || '';
            if (typeInput) typeInput.value = data.tipo === 'GRANDE' ? 'GRANDE (Fútbol 7)' : 'NORMAL (Fútbol 6)';
            if (priceInput) priceInput.value = data.precio ? parseFloat(data.precio).toFixed(2) : '';
            if (descInput) descInput.value = data.descripcion || '';

            if (courtModal) {
                courtModal.show();
            }
        });
    });

    // Modal Confirmation Disable
    document.querySelectorAll('.btn-abrir-deshabilitar').forEach(btn => {
        btn.addEventListener('click', () => {
            const data = btn.dataset;
            if (confirmDisableForm) {
                confirmDisableForm.action = `/admin/canchas/${data.id}/estado`;
            }
            const titleEl = document.getElementById('textoTituloDeshabilitar');
            const messageEl = document.getElementById('mensajeDeshabilitar');

            if (titleEl) titleEl.textContent = `¿Deshabilitar ${data.nombre}?`;
            if (messageEl) {
                messageEl.textContent = `Los clientes dejarán de poder realizar nuevas reservas en ${data.nombre}. Las reservas históricas no se eliminarán.`;
            }

            if (disableModal) {
                disableModal.show();
            }
        });
    });
});
