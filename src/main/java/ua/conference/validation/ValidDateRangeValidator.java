package ua.conference.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import ua.conference.model.Event;

public class ValidDateRangeValidator implements ConstraintValidator<ValidDateRange, Event> {
    @Override
    public boolean isValid(Event event, ConstraintValidatorContext context) {
        if (event == null || event.getStartDate() == null || event.getEndDate() == null
                || !event.getEndDate().isBefore(event.getStartDate())) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("endDate")
                .addConstraintViolation();
        return false;
    }
}
