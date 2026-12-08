package Progs;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Scanner;

import org.testng.annotations.Test;

public class All {

	@Test
	public void ReverseString()
	{/////////
		String str = "Selenium";
        String rev = "";
        for(int i=str.length()-1;i>=0;i--)
        {
        	rev+=str.charAt(i);
        }
        System.out.println(rev);
	}
	
	
	@Test
	public void DuplicateCharacters()
	{
		String str = "DuplicateCharacters";
		Map<Character, Integer> m = new LinkedHashMap<Character, Integer>();
		for(int i=0;i<=str.length()-1;i++)
		{
			m.put(str.charAt(i), m.getOrDefault(str.charAt(i), 0)+1);
		}
		System.out.println(m);
		for(Map.Entry<Character, Integer> ch : m.entrySet())
		{
			if(ch.getValue()>1)
			{
				System.out.println(ch.getKey()+"--->"+ch.getValue());
			}
		}
	}
	
	@Test
	public void FirstNonRepeated()
	{
		String str = "FirstNonRepeated";
		Map<Character, Integer> m = new LinkedHashMap<Character, Integer>();
		for(int i=0;i<str.length()-1;i++)
		{
			m.put(str.charAt(i), m.getOrDefault(str.charAt(i), 0)+1);
		}
		for(Map.Entry<Character, Integer> f : m.entrySet())
		{
			if(f.getValue()==1)
			{
				System.out.println(f.getKey());
				break;
			}
		}
	}
	
	@Test
	public void Palindrome()
	{
		String str = "madam";
		String rev = "";
		
		for(int i=str.length()-1;i>=0;i--)
		{
			rev+=str.charAt(i);
		}
		if(rev.equalsIgnoreCase(str))
		{
			System.out.println(rev);
		}
	}
	
	@Test
	public void Anagram()
	{
		String str1 = "listen";
        String str2 = "silent";
        char[] s = str1.toCharArray();
        char[] st = str2.toCharArray();
        Arrays.sort(s);
        Arrays.sort(st);
        if(Arrays.equals(s, st))
        {
        	System.out.println("Anagrams");
        }
        else
        {
        	System.out.println("Not Anagrams");
		}
	}
	
	@Test
	public void Prime()
	{
		int n=6;
		int count=0;
		for(int i=1;i<=n;i++)
		{
			if(n%i==0)
			{
				count++;
			}
		}
		if(count==2)
		{
			System.out.println(n);
		}
		else {
			System.out.println("Not Prime");
		}
	}
	
	@Test
	public void FibonacciSeries()
	{
		Scanner s = new Scanner(System.in);
		System.out.println("Enter Fibonacci Range");
		int num = s.nextInt(), a=0, b=1, c;
		System.out.println(a+"\n"+b);
		for(int i=1;i<num;i++)
		{
			c=a+b;
			System.out.println(c);
			a=b;b=c;
		}
	}
	
	@Test
	public void Factorial()
	{
		Scanner s = new Scanner(System.in);
		System.out.println("Enter Range");
		int num = s.nextInt(), fact=1;
		if(num<1)
		if (num < 0) throw new IllegalArgumentException("Negative number: " + num);
		for(int i=num;i>0;i--)
		{
			fact=fact*i;
		}
		System.out.println(fact);
	}
	
	@Test
	public void Product()
	{
		Scanner s = new Scanner(System.in);
		System.out.println("Enter Range");
		int num = s.nextInt(), prod=1;
		for(int i=1;i<=num;i++)
		{
			prod=prod*i;
		}
		System.out.println(prod);
	}
	
	
	@Test
	public void EvenOdd()
	{
		Scanner s = new Scanner(System.in);
		System.out.println("Enter Number");
		int num = s.nextInt();
		if(num%2==0)
		{
			System.out.println(num+" is Even");
		}
		else
		{
			System.out.println(num+" is Odd");
		}
	}
	
	
//1. Check whether a number is even or odd.
	
	@Test
	public void evenOdd()
	{
		Scanner s = new Scanner(System.in);
		System.out.println("Enter Number");
		int n = s.nextInt();
		if(n%2==0)
		{
			System.out.println(n+" is Even");
		}
		else
		{
			System.out.println(n+" is Odd");
		}
	}
	
	
//2. Check whether a number is prime or not.
	
	@Test
	public void singlePrime()
	{
		Scanner s = new Scanner(System.in);
		System.out.println("Enter Number");
		int n = s.nextInt();
		for(int i=1;i<=n;i++)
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
				System.out.println(i);
			}
		}
	}
	
	@Test
	public void prime()
	{
		Scanner s = new Scanner(System.in);
		System.out.println("Enter Number");
		int n = s.nextInt();
		for(int i=1;i<=n;i++)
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
				System.out.println(i);
			}
		}
	}
	
//3. Find factorial of a number.
//4. Reverse a number.
//5. Check whether a number is palindrome.
//6. Check whether a number is Armstrong.
//7. Print Fibonacci series.
//8. Find the sum of digits.
//9. Swap two numbers without a third variable.
//10. Find the largest of three numbers.
//11. Check whether a year is a leap year.
//12. Find GCD and LCM of two numbers.
//2. String programs – Very important for QA
//1. Reverse a string.
//2. Reverse a string without using built-in methods.
//3. Check whether a string is palindrome.
//4. Count vowels and consonants.
//5. Count the occurrence of each character.
//6. Find duplicate characters in a string.
//7. Remove duplicate characters.
//8. Find the first non-repeated character.
//9. Find the first repeated character.
//10. Reverse each word in a sentence.
//11. Reverse the order of words.
//12. Count the number of words in a string.
//13. Check whether two strings are anagrams.
//14. Find duplicate words in a sentence.
//15. Remove spaces from a string.
//16. Count uppercase and lowercase letters.
//17. Find the maximum occurring character.
//3. Array programs – Frequently asked
//1. Find the largest element in an array.
//2. Find the smallest element in an array.
//3. Find the second-largest number.
//4. Find the second-smallest number.
//5. Sort an array without using built-in methods.
//6. Reverse an array.
//7. Find duplicate elements in an array.
//8. Remove duplicates from an array.
//9. Find missing numbers in an array.
//10. Find the sum of array elements.
//11. Find common elements between two arrays.
//12. Merge two arrays.
//13. Move zeros to the end.
//14. Find pairs whose sum equals a given number.
//15. Find the frequency of each element.
//4. Collections programs
//1. Remove duplicates from an ArrayList.
//2. Sort an ArrayList.
//3. Sort a HashMap by keys.
//4. Sort a HashMap by values.
//5. Find duplicate elements using HashSet.
//6. Count word frequency using HashMap.
//7. Iterate through HashMap.
//8. Convert ArrayList into an array.
//9. Find common elements between two ArrayLists.
//10. Compare two HashMaps.
//5. Number-based advanced programs
//1. Check perfect number.
//2. Check strong number.
//3. Check automorphic number.
//4. Find prime numbers within a range.
//5. Find factorial using recursion.
//6. Convert decimal to binary.
//7. Find power of a number.
//8. Find sum of even and odd numbers separately.
//9. Find prime factors of a number.
//10. Find the greatest and smallest digit in a number.
//6. OOPs interview programs
//These are important for senior QA Automation interviews.
//1. Class and Object.
//2. Method Overloading.
//3. Method Overriding.
//4. Constructor Overloading.
//5. Inheritance (Single, Multilevel, Hierarchical).
//6. Encapsulation.
//7. Abstraction.
//8. Interface implementation.
//9. Runtime Polymorphism.
//10. this and super keywords.
//11. Static variables and methods.
//12. Final keyword.
//13. Abstract class vs Interface.
//7. Exception handling programs
//1. Try-catch-finally example.
//2. Multiple catch blocks.
//3. Nested try-catch.
//4. Throw vs Throws.
//5. Create a custom exception.
//6. Checked vs Unchecked exceptions.
//7. Exception propagation.
//8. Java 8 programs
//1. Sort a list using Lambda expressions.
//2. Find even numbers using Streams.
//3. Find duplicate elements using Streams.
//4. Find the maximum and minimum numbers.
//5. Count occurrences of characters using Streams.
//6. Find the first non-repeated character.
//7. Convert a list into a map.
//8. Remove duplicates using distinct().
//9. Sort employees by salary.
//10. Find the second-highest salary.
//9. Selenium-related Java interview programs
//These are particularly important for Automation QA.
//1. Write a program to handle multiple windows.
//2. Handle dropdowns using Select class.
//3. Handle alerts.
//4. Handle frames.
//5. Handle dynamic web elements.
//6. Handle stale element exceptions.
//7. Handle NoSuchElementException.
//8. Write reusable wait methods.
//9. Capture screenshots.
//10. Read data from Excel using Apache POI.
//11. Read data from properties files.
//12. Create a reusable WebDriver utility.
//13. Implement DataProvider in TestNG.
//14. Implement RetryAnalyzer.
//15. Implement TestNG listeners.
//16. Execute tests in parallel.
//17. Generate Extent Reports.
//18. Implement Page Object Model.
//
//10. Top 10 programs you should practice first
//High interview priority
//No.	Program	Importance
//1	Reverse a String	Very High
//2	Palindrome String	Very High
//3	Find duplicate characters	Very High
//4	Count character occurrences	Very High
//5	Find second-largest number	Very High
//6	Find missing number in array	Very High
//7	Check Prime Number	Very High
//8	Fibonacci Series	High
//9	Anagram String	High
//10	Remove duplicates from ArrayList	High
	
	
	
	
	@Test
	public void PrimeNumber()
	{
		
	}
}
