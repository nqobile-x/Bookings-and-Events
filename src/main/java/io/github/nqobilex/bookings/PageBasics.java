package io.github.nqobilex.bookings;

import io.github.nqobilex.bookings.business.CurrentBusiness;
import io.github.nqobilex.bookings.business.Membership;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** What layout.html needs on every page. The app's name comes from application.yml, under app.name. */
@ControllerAdvice
class PageBasics {

    private final String name;

    PageBasics(@Value("${app.name}") String name) {
        this.name = name;
    }

    @ModelAttribute("appName")
    String name() {
        return name;
    }

    /** Null when nobody is fully signed in. */
    @ModelAttribute("business")
    Membership business() {
        return CurrentBusiness.isSet() ? CurrentBusiness.get() : null;
    }
}
