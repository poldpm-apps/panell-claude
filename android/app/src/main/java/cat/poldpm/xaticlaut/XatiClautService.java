package cat.poldpm.xaticlaut;

import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.car.app.CarAppService;
import androidx.car.app.Screen;
import androidx.car.app.Session;
import androidx.car.app.validation.HostValidator;

/** L'entrada de XatiClaut a la pantalla del cotxe (Android Auto). */
public final class XatiClautService extends CarAppService {
    @NonNull @Override public HostValidator createHostValidator() {
        // App personal, instal·lada fora de la Play Store: s'accepta qualsevol Android Auto.
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR;
    }

    @NonNull @Override public Session onCreateSession() {
        return new Session() {
            @NonNull @Override public Screen onCreateScreen(@NonNull Intent intent) {
                return new CotxeScreen(getCarContext());
            }
        };
    }
}
