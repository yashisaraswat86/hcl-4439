import org.example.Calc;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.* ;

public class CalcTest {
    Calc obj = new Calc();
    @Test
    public void sumTest(){
        int result = obj.sum(1, 2);
        assertEquals( 3, result);

    }

    @Test
    public void subTest(){
        int result = obj.sub(1, 2);
        assertEquals( -1, result);
    }

    @Test
    public void mulTest(){
        int result = obj.mul(1, 2);
        assertEquals( 2, result);
    }

    @Test
    public void divTest(){
        int result = obj.div(4, 2);
        assertEquals( 2, result);
    }
}
