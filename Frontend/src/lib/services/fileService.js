/**
 * fileService.js — Subida de archivos a MongoDB via backend
 *
 * Flujo de imágenes:
 *   1. Usuario selecciona archivo (jpg/png/webp, máx 8 MB)
 *   2. compressImage() redimensiona a máx 1600px y convierte a WebP/JPEG
 *      con calidad 0.8 → objetivo ≤ 500 KB
 *   3. sha256() calcula el hash del blob comprimido
 *   4. uploadFile() convierte a Base64 y hace POST /api/files
 *   5. El backend devuelve { id, url } donde url = /api/files/{id}
 *   6. El componente guarda solo el id/url, nunca el Base64 en el frontend
 *
 * Flujo de PDF:
 *   1. Usuario selecciona archivo (application/pdf, máx 5 MB)
 *   2. sha256() calcula el hash del PDF original
 *   3. uploadFile() hace POST /api/files con el PDF en Base64
 *   4. El backend devuelve { id, url, sha256 }
 */

const BASE_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080';

// ── Constantes ────────────────────────────────────────────────────────────────
export const IMAGE_ACCEPT  = 'image/jpeg,image/png,image/webp';
export const PDF_ACCEPT    = 'application/pdf';
export const MAX_IMAGE_MB  = 8;
export const MAX_PDF_MB    = 5;
export const MAX_IMAGES    = 8;
export const MAX_IMAGE_PX  = 1600;   // lado largo máx tras compresión
export const IMAGE_QUALITY = 0.80;   // calidad WebP/JPEG


// ── SHA-256 ───────────────────────────────────────────────────────────────────

/**
 * Calcula el SHA-256 de un Blob/File y lo devuelve como string hex.
 * @param {Blob} blob
 * @returns {Promise<string>}
 */
export async function sha256(blob) {
  const buffer = await blob.arrayBuffer();
  const hashBuf = await crypto.subtle.digest('SHA-256', buffer);
  return Array.from(new Uint8Array(hashBuf))
    .map(b => b.toString(16).padStart(2, '0'))
    .join('');
}


// ── Compresión de imagen ──────────────────────────────────────────────────────

/**
 * Comprime una imagen: redimensiona a máx MAX_IMAGE_PX en el lado largo
 * y la convierte a WebP (con fallback a JPEG) con calidad IMAGE_QUALITY.
 *
 * @param {File} file
 * @returns {Promise<Blob>}
 */
export async function compressImage(file) {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const img = new Image();

    img.onload = () => {
      URL.revokeObjectURL(url);

      let { width, height } = img;
      if (width > MAX_IMAGE_PX || height > MAX_IMAGE_PX) {
        if (width >= height) {
          height = Math.round(height * (MAX_IMAGE_PX / width));
          width  = MAX_IMAGE_PX;
        } else {
          width  = Math.round(width  * (MAX_IMAGE_PX / height));
          height = MAX_IMAGE_PX;
        }
      }

      const canvas = document.createElement('canvas');
      canvas.width  = width;
      canvas.height = height;
      const ctx = canvas.getContext('2d');
      ctx.drawImage(img, 0, 0, width, height);

      // Intentar WebP primero, luego JPEG
      canvas.toBlob(
        blob => {
          if (blob) { resolve(blob); return; }
          // Fallback JPEG
          canvas.toBlob(
            b2 => b2 ? resolve(b2) : reject(new Error('No se pudo comprimir la imagen')),
            'image/jpeg', IMAGE_QUALITY
          );
        },
        'image/webp', IMAGE_QUALITY
      );
    };

    img.onerror = () => {
      URL.revokeObjectURL(url);
      reject(new Error('No se pudo cargar la imagen'));
    };

    img.src = url;
  });
}


// ── Validación de archivos ────────────────────────────────────────────────────

/**
 * Valida un File de imagen antes de procesarlo.
 * @returns {string|null} mensaje de error, o null si es válido
 */
export function validateImageFile(file) {
  if (!file) return 'Archivo no encontrado.';
  const allowed = ['image/jpeg', 'image/png', 'image/webp'];
  if (!allowed.includes(file.type)) {
    return `Formato no permitido: ${file.type}. Usa JPG, PNG o WebP.`;
  }
  if (file.size > MAX_IMAGE_MB * 1024 * 1024) {
    return `La imagen supera ${MAX_IMAGE_MB} MB (${(file.size/1024/1024).toFixed(1)} MB).`;
  }
  return null;
}

/**
 * Valida un File PDF antes de procesarlo.
 * @returns {string|null}
 */
export function validatePdfFile(file) {
  if (!file) return 'Archivo no encontrado.';
  // Validar MIME y extensión
  if (file.type !== 'application/pdf' && !file.name.toLowerCase().endsWith('.pdf')) {
    return 'Solo se permiten archivos PDF.';
  }
  if (file.size > MAX_PDF_MB * 1024 * 1024) {
    return `El PDF supera ${MAX_PDF_MB} MB (${(file.size/1024/1024).toFixed(1)} MB).`;
  }
  return null;
}


// ── Conversión Blob → Base64 ──────────────────────────────────────────────────

/**
 * Convierte un Blob/File a string Base64 (sin el prefijo "data:...;base64,").
 * @param {Blob} blob
 * @returns {Promise<string>}
 */
function blobToBase64(blob) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload  = () => {
      const result = reader.result;
      // Quitar el prefijo "data:...;base64,"
      const b64 = result.split(',')[1];
      resolve(b64);
    };
    reader.onerror = () => reject(new Error('Error al leer el archivo'));
    reader.readAsDataURL(blob);
  });
}


// ── Upload ────────────────────────────────────────────────────────────────────

/**
 * Sube un archivo al backend y devuelve la respuesta del servidor.
 *
 * @param {Blob}   blob        — Blob ya comprimido (imagen) o PDF original
 * @param {string} filename    — Nombre del archivo (ej: "imagen.webp")
 * @param {string} contentType — MIME type (ej: "image/webp")
 * @param {string} [sha256Hash]— Hash SHA-256 precalculado (opcional)
 * @param {function} [onProgress] — Callback (progress: 0–1) para feedback visual
 * @returns {Promise<{ id: string, url: string, sha256: string }>}
 */
export async function uploadFile(blob, filename, contentType, sha256Hash = '', onProgress) {
  const base64 = await blobToBase64(blob);

  const body = JSON.stringify({
    filename,
    contentType,
    size:   blob.size,
    sha256: sha256Hash,
    data:   base64,
  });

  // Usar XMLHttpRequest para tener progreso de subida real
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open('POST', `${BASE_URL}/api/files`);
    xhr.setRequestHeader('Content-Type', 'application/json');

    if (onProgress) {
      xhr.upload.addEventListener('progress', (e) => {
        if (e.lengthComputable) onProgress(e.loaded / e.total);
      });
    }

    xhr.onload = () => {
      if (xhr.status >= 200 && xhr.status < 300) {
        try {
          resolve(JSON.parse(xhr.responseText));
        } catch {
          reject(new Error('Respuesta inválida del servidor'));
        }
      } else {
        reject(new Error(`[${xhr.status}] ${xhr.responseText || 'Error al subir archivo'}`));
      }
    };

    xhr.onerror  = () => reject(new Error('Error de red al subir el archivo'));
    xhr.ontimeout = () => reject(new Error('Tiempo de espera agotado'));
    xhr.timeout  = 60_000; // 60 s

    xhr.send(body);
  });
}


// ── Helpers de alto nivel ─────────────────────────────────────────────────────

/**
 * Procesa y sube una imagen completa:
 *   validar → comprimir → sha256 → upload
 *
 * @param {File} file
 * @param {function} [onProgress]
 * @returns {Promise<{ id: string, url: string, sha256: string }>}
 */
export async function processAndUploadImage(file, onProgress) {
  const err = validateImageFile(file);
  if (err) throw new Error(err);

  const compressed = await compressImage(file);
  const hash       = await sha256(compressed);
  const ext        = 'webp'; // siempre WebP tras compresión
  const filename   = `${Date.now()}-${file.name.replace(/\.[^.]+$/, '')}.${ext}`;

  return uploadFile(compressed, filename, 'image/webp', hash, onProgress);
}

/**
 * Procesa y sube un PDF completo:
 *   validar → sha256 → upload
 *
 * @param {File} file
 * @param {function} [onProgress]
 * @returns {Promise<{ id: string, url: string, sha256: string }>}
 */
export async function processAndUploadPdf(file, onProgress) {
  const err = validatePdfFile(file);
  if (err) throw new Error(err);

  const hash     = await sha256(file);
  const filename = `${Date.now()}-${file.name}`;

  return uploadFile(file, filename, 'application/pdf', hash, onProgress);
}

/**
 * Genera la URL de acceso a un archivo por su id.
 * @param {string} fileId
 * @returns {string}
 */
export function fileUrl(fileId) {
  if (!fileId) return '';
  // Si ya es una URL completa (compatibilidad con registros antiguos), devolverla tal cual
  if (fileId.startsWith('http')) return fileId;
  return `${BASE_URL}/api/files/${fileId}`;
}
