package lv.rgsl.generalmusicapp.controller;

import jakarta.validation.Valid;
import lv.rgsl.generalmusicapp.dto.RegisterDto;
import lv.rgsl.generalmusicapp.service.Messages;
import lv.rgsl.generalmusicapp.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {
    private final UserService userService;
    private final Messages messages;

    public AuthController(UserService userService, Messages messages) {
        this.userService = userService;
        this.messages = messages;
    }

    @GetMapping("/login")
    public String login() {
        return "auth/login";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        if (!model.containsAttribute("registerDto")) {
            model.addAttribute("registerDto", new RegisterDto());
        }
        return "auth/register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("registerDto") RegisterDto registerDto,
                           BindingResult bindingResult,
                           RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "auth/register";
        }
        try {
            userService.register(registerDto);
            redirectAttributes.addFlashAttribute("success", messages.get("flash.register.success"));
            return "redirect:/login";
        } catch (IllegalArgumentException ex) {
            bindingResult.reject("registrationError", ex.getMessage());
            return "auth/register";
        }
    }
}
