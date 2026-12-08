package ch.wisv.events.admin.controller;

import ch.wisv.events.core.exception.normal.CommitteeInvalidException;
import ch.wisv.events.core.model.committee.Committee;
import ch.wisv.events.core.service.committee.CommitteeService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Admin pages to add, rename, deactivate and delete committees.
 */
@Controller
@RequestMapping("/administrator/committees")
@PreAuthorize("hasRole('ADMIN')")
public class DashboardCommitteeController extends DashboardController {

    /** Overview page. */
    private static final String REDIRECT_INDEX = "redirect:/administrator/committees";

    /** Model attribute of the committee in the form. */
    private static final String OBJ_COMMITTEE = "committee";

    /** CommitteeService. */
    private final CommitteeService committeeService;

    /**
     * DashboardCommitteeController constructor.
     *
     * @param committeeService of type CommitteeService
     */
    public DashboardCommitteeController(CommitteeService committeeService) {
        this.committeeService = committeeService;
    }

    /**
     * All committees [GET "/"].
     *
     * @param model of type Model
     *
     * @return template
     */
    @GetMapping
    public String index(Model model) {
        model.addAttribute("committees", committeeService.getAll());
        model.addAttribute("eventCounts", committeeService.countEventsPerCommittee());

        return "admin/committees/index";
    }

    /**
     * Form for a new committee [GET "/create"].
     *
     * @param model of type Model
     *
     * @return template
     */
    @GetMapping("/create")
    public String create(Model model) {
        if (!model.containsAttribute(OBJ_COMMITTEE)) {
            model.addAttribute(OBJ_COMMITTEE, new Committee());
        }
        model.addAttribute("isNew", true);

        return "admin/committees/committee";
    }

    /**
     * Add a committee [POST "/create"].
     *
     * @param redirect    of type RedirectAttributes
     * @param name        group name
     * @param displayName display name
     *
     * @return redirect
     */
    @PostMapping("/create")
    public String create(
            RedirectAttributes redirect,
            @RequestParam(defaultValue = "") String name,
            @RequestParam(defaultValue = "") String displayName
    ) {
        try {
            Committee committee = committeeService.create(name, displayName);
            redirect.addFlashAttribute(FLASH_SUCCESS, "Committee " + committee.getDisplayName() + " has been added.");

            return REDIRECT_INDEX;
        } catch (CommitteeInvalidException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());
            redirect.addFlashAttribute(OBJ_COMMITTEE, new Committee(name, displayName));

            return REDIRECT_INDEX + "/create";
        }
    }

    /**
     * Form to change a committee [GET "/edit/{name}"].
     *
     * @param model    of type Model
     * @param redirect of type RedirectAttributes
     * @param name     committee name
     *
     * @return template or redirect
     */
    @GetMapping("/edit/{name}")
    public String edit(Model model, RedirectAttributes redirect, @PathVariable String name) {
        return committeeService.get(name).map(committee -> {
            if (!model.containsAttribute(OBJ_COMMITTEE)) {
                model.addAttribute(OBJ_COMMITTEE, committee);
            }
            model.addAttribute("isNew", false);

            return "admin/committees/committee";
        }).orElseGet(() -> {
            redirect.addFlashAttribute(FLASH_ERROR, "Committee " + name + " does not exist.");

            return REDIRECT_INDEX;
        });
    }

    /**
     * Change a committee [POST "/edit/{name}"].
     *
     * @param redirect    of type RedirectAttributes
     * @param name        committee name
     * @param displayName new display name
     * @param active      whether the committee is offered for new events and webhooks
     *
     * @return redirect
     */
    @PostMapping("/edit/{name}")
    public String edit(
            RedirectAttributes redirect,
            @PathVariable String name,
            @RequestParam(defaultValue = "") String displayName,
            @RequestParam(defaultValue = "false") boolean active
    ) {
        try {
            Committee committee = committeeService.update(name, displayName, active);
            redirect.addFlashAttribute(FLASH_SUCCESS, "Committee " + committee.getDisplayName() + " has been saved.");

            return REDIRECT_INDEX;
        } catch (CommitteeInvalidException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());

            return REDIRECT_INDEX + "/edit/" + committeeService.get(name).map(Committee::getName).orElse("");
        }
    }

    /**
     * Delete a committee that nothing uses [POST "/delete/{name}"].
     *
     * @param redirect of type RedirectAttributes
     * @param name     committee name
     *
     * @return redirect
     */
    @PostMapping("/delete/{name}")
    public String delete(RedirectAttributes redirect, @PathVariable String name) {
        try {
            String displayName = committeeService.displayName(name);
            committeeService.delete(name);
            redirect.addFlashAttribute(FLASH_SUCCESS, "Committee " + displayName + " has been deleted.");
        } catch (CommitteeInvalidException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());
        }

        return REDIRECT_INDEX;
    }
}
