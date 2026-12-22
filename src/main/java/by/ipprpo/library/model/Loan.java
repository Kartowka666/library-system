package by.ipprpo.library.model;

import java.time.LocalDate;

/** Выдача книги: кому и до какого числа. */
public class Loan {
    private final String readerName;
    private final LocalDate dueDate;

    public Loan(String readerName, LocalDate dueDate) {
        this.readerName = readerName;
        this.dueDate = dueDate;
    }

    public String getReaderName() {
        return readerName;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }
}
