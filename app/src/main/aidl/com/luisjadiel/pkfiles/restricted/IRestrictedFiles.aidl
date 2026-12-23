package com.luisjadiel.pkfiles.restricted;

import android.os.ParcelFileDescriptor;

/** Solo lectura: no hay ningún método para borrar ni escribir. */
interface IRestrictedFiles {
    // Número fijo que Shizuku usa para cerrar el servicio.
    void destroy() = 16777114;
    int count(String path) = 1;
    String[] list(String path, int offset, int limit) = 2;
    ParcelFileDescriptor open(String path) = 3;
}
