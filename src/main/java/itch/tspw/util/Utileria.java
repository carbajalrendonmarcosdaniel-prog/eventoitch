package itch.tspw.util;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

public class Utileria {

    public static String guardarArchivo(MultipartFile multiPart, String ruta) {
        String nombreOriginal = multiPart.getOriginalFilename();
        nombreOriginal = nombreOriginal.replace(" ", "_");
        String nombreFinal = UUID.randomUUID().toString() + "_" + nombreOriginal;
        try {
            File directorio = new File(ruta);
            if (!directorio.exists()) {
                directorio.mkdirs();
            }
            File imageFile = new File(ruta + nombreFinal);
            multiPart.transferTo(imageFile);
            return nombreFinal;
        } catch (IOException e) {
            System.out.println("Error: " + e.getMessage());
            return null;
        }
    }
}