package com.mockmate.engine;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;

@RestController
@RequestMapping("/api/v1/sessions")
public class HistoryController {
    private final HistoryService history;

    public HistoryController(HistoryService history) {
        this.history = history;
    }

    @GetMapping
    public HistoryService.Result list(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                                      @RequestParam(name = "round", required = false) String round,
                                      @RequestParam(name = "days", required = false) Integer days,
                                      @RequestParam(name = "page", defaultValue = "1") int page) {
        return history.history(caller.id(), round, days, page);
    }

    @GetMapping("/active")
    public HistoryService.Active active(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller) {
        return history.active(caller.id());
    }
}