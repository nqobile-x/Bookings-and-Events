package io.github.nqobilex.bookings.area;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.util.List;
import java.util.UUID;

@Controller
@RequestMapping("/app/setup/areas")
class AreaPages {

    private final Areas areas;

    AreaPages(Areas areas) {
        this.areas = areas;
    }

    @ModelAttribute("week")
    DayOfWeek[] week() {
        return DayOfWeek.values();
    }

    @GetMapping
    String list(Model model) {
        return page(model, new NewArea("", List.of()));
    }

    @GetMapping("/{id}")
    String one(@PathVariable UUID id, Model model) {
        // Someone else's area and an area that never existed give the same answer.
        model.addAttribute("area", areas.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        return "area";
    }

    @PostMapping
    String add(@Valid @ModelAttribute("form") NewArea form, BindingResult problems, Model model) {
        if (problems.hasErrors()) {
            return page(model, form);
        }
        areas.add(form.name().strip(), form.days());
        return "redirect:/app/setup/areas";
    }

    private String page(Model model, NewArea form) {
        model.addAttribute("areas", areas.all());
        model.addAttribute("form", form);
        return "areas";
    }

    record NewArea(@NotBlank(message = "Give the area a name.") @Size(max = 60, message = "Use 60 letters or fewer.")
                   String name, List<DayOfWeek> days) {
        NewArea {
            days = days == null ? List.of() : days;
        }
    }
}
