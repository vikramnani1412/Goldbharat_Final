package TimeSaving;

import java.util.Scanner;

import org.testng.annotations.Test;

public class Java {

	@Test
	void Progs()
	{
		reversEaStringWithoutUsingReverse();
		prime();
	}
	
	public void reversEaStringWithoutUsingReverse()
	{
		String str = "asdfghjkl";
		String rev = "";
		for(int i=str.length()-1;i>=0;i--)
		{
			rev+=str.charAt(i);
		}
		System.out.println(rev);
	}
	
	public void prime()
	{
		Scanner s = new Scanner(System.in);
		System.out.println("Enter Range");
		int Range = s.nextInt();
		for(int i=1;i<=Range;i++)
		{
			int count=0;
			for(int j=2;j<=i;j++)
			{
				if(i%j==0)
				{
					count++;
				}
			}
			if(count==1)
			{
				System.out.println(i+" is Prime");
			}
		}
	}
	
}
