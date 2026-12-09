package by.ipprpo.library;

import by.ipprpo.library.model.Book;
import by.ipprpo.library.model.Reader;
import by.ipprpo.library.repository.BookRepository;
import by.ipprpo.library.repository.InMemoryBookRepository;
import by.ipprpo.library.service.LibraryService;

public class Main {
    public static void main(String[] args) {
        BookRepository repository = new InMemoryBookRepository();
        LibraryService library = new LibraryService(repository);

        library.addBook(new Book("Война и мир", "Толстой"));
        library.addBook(new Book("1984", "Оруэлл"));

        Reader reader1 = new Reader("Иван");
        Reader reader2 = new Reader("Петр");

       
        library.issueBook("Война и мир", reader1);


        try {
            library.issueBook("Война и мир", reader2);
        } catch (Exception ignored) {
       
        }

       
        library.returnBook("Война и мир");

        library.issueBook("Война и мир", reader2);

   
        try {
            library.returnBook("1984");
        } catch (Exception ignored) {
   
        }

      
        try {
            library.issueBook("Несуществующая книга", reader1);
        } catch (Exception ignored) {
       
        }

    
        try {
            library.issueBook("1984", null);
        } catch (Exception ignored) {
     
        }
    }
}