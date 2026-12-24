package com.luisjadiel.pkfiles.restricted;

import android.os.ParcelFileDescriptor;

/** Los cambios se limitan a Android/data y obb; lo comprueba el propio servicio. */
interface IRestrictedFiles {
    // Número fijo que Shizuku usa para cerrar el servicio.
    void destroy() = 16777114;
    int count(String path) = 1;
    String[] list(String path, int offset, int limit) = 2;
    ParcelFileDescriptor open(String path) = 3;
    void mkdir(String parent, String name) = 4;
    void rename(String path, String name) = 5;
    void remove(String path, boolean backup) = 6;
    void transfer(String source, String folder, boolean move) = 7;
    void write(String path, in ParcelFileDescriptor data, boolean backup) = 8;
}
