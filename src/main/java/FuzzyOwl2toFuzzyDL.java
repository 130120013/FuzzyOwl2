// package main.java;

import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.*;

import fuzzyowl2.*;

import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.vocab.*;


/**
 * Class translating from OWL 2 into fuzzyDL syntax.
 *
 * @author Fernando Bobillo
 */
public class FuzzyOwl2toFuzzyDL extends FuzzyOwl2
{

	private final double EPSILON = 0.001;
	/*
	private final double DOUBLE_MIN_VALUE = -1000000;
	private final double DOUBLE_MAX_VALUE = 1000000;
	private final int INTEGER_MIN_VALUE = -1000000;
	private final int INTEGER_MAX_VALUE = 1000000;
	*/
	private final double DOUBLE_MAX_VALUE = 1000 * (double) Integer.MAX_VALUE;
	private final double DOUBLE_MIN_VALUE = -DOUBLE_MAX_VALUE;
	
	private final int INTEGER_MAX_VALUE = 100000000;
	private final int INTEGER_MIN_VALUE = -INTEGER_MAX_VALUE;
	
	;
	
	private Set<String> booleanDatatypes;
	private Set<String> dataProperties;
	private Set<String> numericalDatatypes;
	private Set<String> objectProperties;
	private Set<String> stringDatatypes;
	private Set<String> processedFunctionalDataProperties;
	private Set<String> processedFunctionalObjectProperties;

	/**
	 * Log file
	 */
	protected static PrintStream logFile;


	public FuzzyOwl2toFuzzyDL(String input, String output)
	{
		super(input, output);
		booleanDatatypes = new HashSet<String>();
		dataProperties = new HashSet<String>();
		numericalDatatypes = new HashSet<String>(); 
		objectProperties = new HashSet<String>();
		stringDatatypes = new HashSet<String>();
		processedFunctionalDataProperties =  new HashSet<String>();
		processedFunctionalObjectProperties =  new HashSet<String>();
		
		try {
			logFile = new PrintStream(new FileOutputStream(output + ".log"));
		}
		catch (Exception ex)
		{
			System.out.println("Could not create log file: " + output + ".log");
		}
	}

	

	/**
	 * Prints an error string in the standard error.
	 * The parameter could be used in the future to write in the desired PrintStream.
	 */
	protected static void printError(String s)
	{
		logFile.println(s);
	}


	@Override
	protected String getIndividualName(OWLIndividual i)
	{
		if (i.isAnonymous())
			return i.toString();
		else
			return( getShortName( i.asOWLNamedIndividual() ));
	}


	@Override
	protected String getTopConceptName()
	{
		return("*top*");
	}


	@Override
	protected String getBottomConceptName()
	{
		return("*bottom*");
	}


	@Override
	protected String getAtomicConceptName(OWLClass c)
	{
		return getShortName(c);
	}


	@Override
	protected String getObjectIntersectionOfName(Set<OWLClassExpression> operands)
	{
		if (operands.size() == 1)
			return getClassName(operands.iterator().next());

		String s = "(and ";
		for(OWLClassExpression c : operands)
			s += getClassName(c) + " ";
		s += ")";
		return s;
	}


	@Override
	protected String getObjectUnionOfName(Set<OWLClassExpression> operands)
	{
		if (operands.size() == 1)
			return getClassName(operands.iterator().next());

		String s = "(or ";
		for(OWLClassExpression c : operands)
			s += getClassName(c) + " ";
		s += ")";
		return s;
	}


	@Override
	protected String getObjectSomeValuesFromName(OWLObjectPropertyExpression p, OWLClassExpression c)
	{
		return "(some " + getObjectPropertyName(p) + " " + getClassName(c) + " )";
	}


	@Override
	protected String getObjectAllValuesFromName(OWLObjectPropertyExpression p, OWLClassExpression c)
	{
		return "(all " + getObjectPropertyName(p) + " " + getClassName(c) + " )";
	}


	@Override
	protected String getDataSomeValuesFromName(OWLDataPropertyExpression p, OWLDataRange range)
	{
		DataRangeType type = range.getDataRangeType();
		if (type == DataRangeType.DATATYPE)
		{
			String datatypeName = pm.getShortForm(range.asOWLDatatype());
			if (fuzzyDatatypes.containsKey(datatypeName))
				return "(some " + getDataPropertyName(p) + " " + datatypeName + ")";
			else
			{
				OWLDatatype d = range.asOWLDatatype();
				String dpName = getDataPropertyName(p) ;

				if (isRealDatatype(d) || isIntegerDatatype(d))
				{
					if (! numericalDatatypes.contains(dpName))
					{
						numericalDatatypes.add(dpName);
						writeFunctionalDataPropertyAxiom(p);
						if (isRealDatatype(d))
							print("(range " + dpName+ " *real* " + String.format("%.20f",DOUBLE_MIN_VALUE) + " " + String.format("%.20f",DOUBLE_MAX_VALUE) + " )");
						else if (isIntegerDatatype(d))
						{
							int[] k = getK1andK2(d.toString());
							print("(range " + dpName+ " *integer* " + k[0] + " " + k[1] + " )");
						}
					}
					if (isRealDatatype(d))
						return "(>= " + dpName + " " + String.format("%.20f",DOUBLE_MIN_VALUE) + ")";
					else if (isIntegerDatatype(d))
						return "(>= " + dpName + " " + INTEGER_MIN_VALUE + ")";
				}
				else if (d.isBoolean())
				{
					return "(= " + getDataPropertyName(p) + " " + d + ")";
				}
			}
		}
		else if (type == DataRangeType.DATA_ONE_OF)
		{
			OWLDataOneOf o = (OWLDataOneOf) range;
			Set<OWLLiteral> set = o.getValues();
			if (set.isEmpty() == false)
			{
				OWLLiteral lit = set.iterator().next();
				return "(= " + getDataPropertyName(p) + " " + lit.getLiteral() + ")";
			}
		}
		
		System.err.println("Data some values restriction with range " + range + " and type " + type +" not supported");
		printError("DataSomeValuesFrom( " + p + " " + range + " )");
		return null;
	}
	
	
	private int[] getK1andK2(String name)
	{
		int k[] = new int[2];
		k[0] = INTEGER_MIN_VALUE;
		k[1]  = INTEGER_MAX_VALUE;
		if (name.equals("xsd:nonPositiveInteger"))
			k[1] = 0;
		else if (name.equals("xsd:negativeInteger") )
			k[1] = -1;		
		else if (name.equals("xsd:nonNegativeInteger") )	
			k[0] = 0;
		else if (name.equals("xsd:positiveInteger") )
			k[0] = 1;
		return k;
	}


	protected boolean isRealDatatype(OWLDatatype d)
	{
		// xsd:double, xsd:float
		if (d.isDouble() || d.isFloat())
			return true;

		String name = d.toString();
		return name.equals("owl:real") ||
			name.equals("owl:rational") ||
			name.equals("xsd:decimal");
	}

	
	protected boolean isIntegerDatatype(OWLDatatype d)
	{
		// xsd:integer
		if (d.isInteger() )
			return true;

		String name = d.toString();
		return name.equals("xsd:int") ||
			name.equals("xsd:nonNegativeInteger") ||
			name.equals("xsd:nonPositiveInteger") ||
			name.equals("xsd:positiveInteger") ||
			name.equals("xsd:negativeInteger") ||
			name.equals("xsd:long") ||
			name.equals("xsd:short") ||
			name.equals("xsd:byte") ||
			name.equals("xsd:unsignedLong") ||
			name.equals("xsd:unsignedInt") ||
			name.equals("xsd:unsignedShort") ||
			name.equals("xsd:unsignedByte");		
	}


	protected boolean isRealDatatype(OWLLiteral d)
	{
		// xsd:double, xsd:float
		if (d.isDouble() || d.isFloat())
			return true;

		String name = d.toString();
		return name.contains("owl:real") ||
			name.contains("owl:rational") ||
			name.contains("xsd:decimal");
	}

	
	protected boolean isIntegerDatatype(OWLLiteral d)
	{
		// xsd:integer
		if (d.isInteger() )
			return true;

		String name = d.toString();
		return name.contains("xsd:int") ||
			name.contains("xsd:nonNegativeInteger") ||
			name.contains("xsd:nonPositiveInteger") ||
			name.contains("xsd:positiveInteger") ||
			name.contains("xsd:negativeInteger") ||
			name.contains("xsd:long") ||
			name.contains("xsd:short") ||
			name.contains("xsd:byte") ||
			name.contains("xsd:unsignedLong") ||
			name.contains("xsd:unsignedInt") ||
			name.contains("xsd:unsignedShort") ||
			name.contains("xsd:unsignedByte");		
	}


	@Override
	protected String getDataAllValuesFromName(OWLDataPropertyExpression p, OWLDataRange range)
	{
		DataRangeType type = range.getDataRangeType();
		if (type == DataRangeType.DATATYPE)
		{
			String datatypeName = pm.getShortForm(range.asOWLDatatype());
			if (fuzzyDatatypes.containsKey(datatypeName))
				return "(all " + getDataPropertyName(p) + " " + datatypeName + ")";
		}

		System.err.println("Data all values restriction with range " + range + " not supported");
		printError("DataAllValuesFrom( " + p + " " + range + " )");
		return null;
	}


	@Override
	protected String getObjectComplementOfName(OWLClassExpression c)
	{
		return "(not " + getClassName(c) + " )";
	}


	@Override
	protected String getObjectHasSelfName(OWLObjectPropertyExpression p)
	{
		return "(self " + getObjectPropertyName(p) + ")";
	}


	@Override
	protected String getObjectOneOfName(Set<OWLIndividual> set)
	{
		System.err.println("OneOf concept not supported");
		String setName = set.toString().replaceAll("\\[", "").replaceAll(",", "").replaceAll("\\]", "");
		printError("OneOf( " + setName + " )");
		return null;
	}


	@Override
	protected String getObjectHasValueName(OWLObjectPropertyExpression p, OWLIndividual i)
	{
		return "(b-some " + getObjectPropertyName(p) + " " + getIndividualName(i) + ")";
	}


	@Override
	protected String getDataHasValueName(OWLDataPropertyExpression p, OWLLiteral lit)
	{
		String dpName = getDataPropertyName(p) ;
		if (isIntegerDatatype(lit) || isRealDatatype(lit))
		{
			if (! numericalDatatypes.contains(dpName))
			{
				numericalDatatypes.add(dpName);
				writeFunctionalDataPropertyAxiom(p);
				if (isRealDatatype(lit))
					print("(range " + dpName+ " *real* " + String.format("%.20f",DOUBLE_MIN_VALUE) + " " + String.format("%.20f",DOUBLE_MAX_VALUE) + " )");
				else if (isIntegerDatatype(lit))
				{
					int[] k = getK1andK2(lit.toString());
					print("(range " + dpName+ " *integer* " + k[0] + " " + k[1] + " )");
				}
			}
			return "(= " + dpName + " " + lit.getLiteral() + ")";
		}
		else if (lit.isBoolean())
		{
			if (! booleanDatatypes.contains(dpName))
			{
				booleanDatatypes.add(dpName);
				writeFunctionalDataPropertyAxiom(p);
				print("(range " + dpName+ " *boolean*)");
			}
			return "(= " + dpName + " " + lit.getLiteral() + ")";
		}
		else
		{				
			System.err.println("Data hasValue restriction with literal " + lit + " not supported");
			printError("DataHasValue( " + p + " " + lit + " )");			
			return null;
		}
	}


	@Override
	protected String getObjectMinCardinalityRestrictionName(int card, OWLObjectPropertyExpression p, OWLClassExpression c)
	{
		System.err.println("Object min cardinality restriction not supported");
		printError("ObjectMinCardinalityRestriction( " + card + " " + p + " " + c + " )");
		return null;
	}


	@Override
	protected String getObjectMinCardinalityRestrictionName(int card, OWLObjectPropertyExpression p)
	{
		System.err.println("Object min cardinality restriction not supported");
		printError("ObjectMinCardinalityRestriction( " + card + " " + p + " )");
		return null;
	}


	@Override
	protected String getObjectMaxCardinalityRestrictionName(int card, OWLObjectPropertyExpression p, OWLClassExpression c)
	{
		System.err.println("Object max cardinality restriction not supported");
		printError("ObjectMaxCardinalityRestriction( " + card + " " + p + " " + c + " )");
		return null;
	}


	@Override
	protected String getObjectMaxCardinalityRestrictionName(int card, OWLObjectPropertyExpression p)
	{
		System.err.println("Object max cardinality restriction not supported");
		printError("ObjectMaxCardinalityRestriction( " + card + " " + p + " )");
		return null;
	}


	@Override
	protected String getObjectExactCardinalityRestrictionName(int card, OWLObjectPropertyExpression p, OWLClassExpression c)
	{
		System.err.println("Object exact cardinality restriction not supported");
		printError("ObjectExactCardinalityRestriction( " + card + " " + p + " " + c + " )");
		return null;
	}


	@Override
	protected String getObjectExactCardinalityRestrictionName(int card, OWLObjectPropertyExpression p)
	{
		System.err.println("Object exact cardinality restriction not supported");
		printError("ObjectExactCardinalityRestriction( " + card + " " + p + " )");
		return null;
	}


	@Override
	protected String getDataMinCardinalityRestrictionName(int card, OWLDataPropertyExpression p, OWLDataRange range)
	{
		System.err.println("Data min cardinality restriction not supported");
		printError("DataMinCardinalityRestriction( " + card + " " + p + " " + range + " )");
		return null;
	}


	@Override
	protected String getDataMinCardinalityRestrictionName(int card, OWLDataPropertyExpression p)
	{
		System.err.println("Data min cardinality restriction not supported");
		printError("DataMinCardinalityRestriction( " + card + " " + p + " )");
		return null;
	}


	@Override
	protected String getDataMaxCardinalityRestrictionName(int card, OWLDataPropertyExpression p, OWLDataRange range)
	{
		System.err.println("Data max cardinality restriction not supported");
		printError("DataMaxCardinalityRestriction( " + card + " " + p + " " + range + " )");
		return null;
	}


	@Override
	protected String getDataMaxCardinalityRestrictionName(int card, OWLDataPropertyExpression p)
	{
		System.err.println("Data max cardinality restriction not supported");
		printError("DataMaxCardinalityRestriction( " + card + " " + p + " )");
		return null;
	}


	@Override
	protected String getDataExactCardinalityRestrictionName(int card, OWLDataPropertyExpression p, OWLDataRange range)
	{
		System.err.println("Data exact cardinality restriction not supported");
		printError("DataExactCardinalityRestriction( " + card + " " + p + " " + range + " )");
		return null;
	}


	@Override
	protected String getDataExactCardinalityRestrictionName(int card, OWLDataPropertyExpression p)
	{
		System.err.println("Data exact cardinality restriction not supported");
		printError("DataExactCardinalityRestriction( " + card + " " + p + " )");
		return null;
	}


	@Override
	protected String getTopObjectPropertyName()
	{
		System.err.println("Top object property not supported");
		return null;
	}


	@Override
	protected String getBottomObjectPropertyName()
	{
		System.err.println("Bottom object property not supported");
		return null;
	}


	@Override
	protected String getAtomicObjectPropertyName(OWLObjectProperty p)
	{
		String aux = getShortName(p);
		if (dataProperties.contains(aux))
			aux = "_op@" + aux;
		else
			objectProperties.add(aux);
		return aux;
	}


	@Override
	protected String getTopDataPropertyName()
	{
		System.err.println("Top data property not supported");
		return null;
	}


	@Override
	protected String getBottomDataPropertyName()
	{
		System.err.println("Bottom data property not supported");
		return null;
	}


	@Override
	protected String getAtomicDataPropertyName(OWLDataProperty p)
	{
		String aux = getShortName(p);
		if (objectProperties.contains(aux))
			aux = "_dp@" + aux;
		else
			dataProperties.add(aux);
		return aux;
	}


	@Override
	protected void writeFuzzyLogic(FuzzyLogic logic)
	{
		print("(define-fuzzy-logic " + logic + ")");
	}


	@Override
	protected void writeConceptDeclaration(OWLClassExpression c)
	{
		print("(define-primitive-concept " + getClassName(c) + " " + getTopConceptName() + " )");
	}


	@Override
	protected void writeDataPropertyDeclaration(OWLDataPropertyExpression dp)
	{
		writeFunctionalDataPropertyAxiom(dp);
		print("(range " + getDataPropertyName(dp) + " *string* )");
	}


	@Override
	protected void writeObjectPropertyDeclaration(OWLObjectPropertyExpression op)
	{

	}


	@Override
	protected void writeTriangularModifierDefinition(String name, TriangularModifier mod)
	{
		double a = mod.getA();
		double b = mod.getB();
		double c = mod.getC();
		print("(define-modifier " + name + " triangular-modifier(" + String.format("%.20f",a) + ", " + String.format("%.20f",b) + ", " + String.format("%.20f",c) + ") )");
	}


	@Override
	protected void writeLinearModifierDefinition(String name, LinearModifier mod)
	{
		double c = mod.getC();
		print("(define-modifier " + name + " linear-modifier(" + String.format("%.20f",c) + ") )");
	}


	@Override
	protected void writeLeftShoulderFunctionDefinition(String name, LeftShoulderFunction f)
	{
		double k1 = f.getMinValue();
		double k2 = f.getMaxValue();
		double a = f.getA();
		double b = f.getB();
		print("(define-fuzzy-concept " + name + " left-shoulder(" +
				String.format("%.20f",k1) + ", " + String.format("%.20f",k2) + ", " + String.format("%.20f",a) + ", " + String.format("%.20f",b) + ") )");
	}


	@Override
	protected void writeRightShoulderFunctionDefinition(String name, RightShoulderFunction f)
	{
		double k1 = f.getMinValue();
		double k2 = f.getMaxValue();
		double a = f.getA();
		double b = f.getB();
		print("(define-fuzzy-concept " + name + " right-shoulder(" +
				String.format("%.20f",k1) + ", " + String.format("%.20f",k2) + ", " + String.format("%.20f",a) + ", " + String.format("%.20f",b) + ") )");
	}


	@Override
	protected void writeLinearFunctionDefinition(String name, LinearFunction f)
	{
		double k1 = f.getMinValue();
		double k2 = f.getMaxValue();
		double a = f.getA();
		double b = f.getB();
		print("(define-fuzzy-concept " + name + " linear(" +
				String.format("%.20f",k1) + ", " + String.format("%.20f",k2) + ", " + String.format("%.20f",a) + ", " + String.format("%.20f",b) + ") )");
	}


	@Override
	protected void writeTriangularFunctionDefinition(String name, TriangularFunction f)
	{
		double k1 = f.getMinValue();
		double k2 = f.getMaxValue();
		double a = f.getA();
		double b = f.getB();
		double c = f.getC();
		print("(define-fuzzy-concept " + name + " triangular(" +
				String.format("%.20f",k1) + ", " + String.format("%.20f",k2) + ", " + String.format("%.20f",a) + ", " + String.format("%.20f",b) + ", " + String.format("%.20f",c) + ") )");
	}


	@Override
	protected void writeTrapezoidalFunctionDefinition(String name, TrapezoidalFunction f)
	{
		double k1 = f.getMinValue();
		double k2 = f.getMaxValue();
		double a = f.getA();
		double b = f.getB();
		double c = f.getC();
		double d = f.getD();
		print("(define-fuzzy-concept " + name + " trapezoidal(" +
				String.format("%.20f",k1) + ", " + String.format("%.20f",k2) + ", " + String.format("%.20f",a) + ", " + String.format("%.20f",b) + ", " + String.format("%.20f",c) + ", " + String.format("%.20f",d) + ") )");
	}


	@Override
	protected void writeModifiedFunctionDefinition(String name, ModifiedFunction dat)
	{
		print("(define-concept " + name + " ( " + dat.getMod() + " " + dat.getD() + " ) )");
	}


	@Override
	protected void writeModifiedPropertyDefinition(String name, ModifiedProperty c)
	{
		System.err.println("Modified property not supported");
		printError("EquivalentObjectProperties( " + name + " < " + c.getFuzzyModifier() + " " + c.getFuzzyProperty() + "> )");
	}


	@Override
	protected void writeModifiedConceptDefinition(String name, ModifiedConcept c)
	{
		print("(define-concept " + name + " (" + c.getFuzzyModifier() + " " +
			c.getFuzzyConcept() + ") )");
	}


	@Override
	protected void writeFuzzyNominalConceptDefinition(String name, FuzzyNominalConcept c)
	{
		System.err.println("Fuzzy nominal not supported");
		printError("EquivalentConcepts( " + name + " OneOf( " + String.format("%.20f",c.getDegree()) + " / " + c.getIndividual() + " ) )");		
	}


	@Override
	protected void writeWeightedConceptDefinition(String name, WeightedConcept c)
	{
		print("(define-concept " + name + " (" + String.format("%.20f",c.getWeight()) + " " +
			c.getFuzzyConcept() + ") )");
	}


	@Override
	protected void writeWeightedMaxConceptDefinition(String name, WeightedMaxConcept c)
	{
		String s = "(define-concept " + name + " (w-max ";
		List<WeightedConcept> list = c.getWeightedConcepts();
		WeightedConcept wc = list.get(0);
		s += "(" + String.format("%.20f",wc.getWeight()) + " " + wc.getFuzzyConcept().toString() + ")";

		for(int i=1; i<list.size(); i++)
		{
			wc = list.get(i);
			s += " (" + String.format("%.20f",wc.getWeight()) + " " + wc.getFuzzyConcept() + ")";
		}
		s += " ) )";
		print(s);
	}


	@Override
	protected void writeWeightedMinConceptDefinition(String name, WeightedMinConcept c)
	{
		String s = "(define-concept " + name + " (w-min ";
		List<WeightedConcept> list = c.getWeightedConcepts();
		WeightedConcept wc = list.get(0);
		s += "(" + String.format("%.20f",wc.getWeight()) + " " + wc.getFuzzyConcept().toString() + ")";

		for(int i=1; i<list.size(); i++)
		{
			wc = list.get(i);
			s += " (" + String.format("%.20f",wc.getWeight()) + " " + wc.getFuzzyConcept() + ")";
		}
		s += " ) )";
		print(s);
	}


	@Override
	protected void writeWeightedSumConceptDefinition(String name, WeightedSumConcept c)
	{
		String s = "(define-concept " + name + " (w-sum ";
		List<WeightedConcept> list = c.getWeightedConcepts();
		WeightedConcept wc = list.get(0);
		s += "(" + String.format("%.20f",wc.getWeight()) + " " + wc.getFuzzyConcept().toString() + ")";

		for(int i=1; i<list.size(); i++)
		{
			wc = list.get(i);
			s += " (" + String.format("%.20f",wc.getWeight()) + " " + wc.getFuzzyConcept() + ")";
		}
		s += " ) )";
		print(s);
	}


	@Override
	protected void writeOwaConceptDefinition(String name, OwaConcept c)
	{
		String s = "(define-concept " + name + " (owa (";
		List<Double> w = c.getWeights();
		s += String.format("%.20f",w.get(0));
		for(int i=1; i<w.size(); i++)
			s += " " + String.format("%.20f",w.get(i));
		s += ") (";
		List<String> list = c.getConcepts();
		s += list.get(0);
		for(int i=1; i<list.size(); i++)
			s += " " + list.get(i).toString();
		s += ") ) )";
		print(s);
	}


	@Override
	protected void writeChoquetConceptDefinition(String name, ChoquetConcept c)
	{
		String s = "(define-concept " + name + " (choquet (";
		List<Double> w = c.getWeights();
		s += String.format("%.20f",w.get(0));
		for(int i=1; i<w.size(); i++)
			s += " " + String.format("%.20f",w.get(i));
		s += ") (";
		List<String> list = c.getConcepts();
		s += list.get(0);
		for(int i=1; i<list.size(); i++)
			s += " " + list.get(i).toString();
		s += ") ) )";
		print(s);
	}


	@Override
	protected void writeSugenoConceptDefinition(String name, SugenoConcept c)
	{
		String s = "(define-concept " + name + " (sugeno (";
		List<Double> w = c.getWeights();
		s += String.format("%.20f",w.get(0));
		for(int i=1; i<w.size(); i++)
			s += " " + String.format("%.20f",w.get(i));
		s += ") (";
		List<String> list = c.getConcepts();
		s += list.get(0);
		for(int i=1; i<list.size(); i++)
			s += " " + list.get(i).toString();
		s += ") ) )";
		print(s);
	}


	@Override
	protected void writeQuasiSugenoConceptDefinition(String name, QuasiSugenoConcept c)
	{
		String s = "(define-concept " + name + " (q-sugeno (";
		List<Double> w = c.getWeights();
		s += String.format("%.20f",w.get(0));
		for(int i=1; i<w.size(); i++)
			s += " " + String.format("%.20f",w.get(i));
		s += ") (";
		List<String> list = c.getConcepts();
		s += list.get(0);
		for(int i=1; i<list.size(); i++)
			s += " " + list.get(i).toString();
		s += ") ) )";
		print(s);
	}


	@Override
	protected void writeQowaConceptDefinition(String name, QowaConcept c)
	{
		String s = "(define-concept " + name + " (q-owa " + c.getQuantifier() + " ";
		List<String> list = c.getConcepts();
		s += list.get(0);
		for(int i=1; i<list.size(); i++)
			s += " " + list.get(i).toString();
		s += ") )";
		print(s);
	}


	@Override
	protected void writeConceptAssertionAxiom(OWLIndividual i, OWLClassExpression c, double d)
	{
		print("(instance " + getIndividualName(i) + " " + getClassName(c) + " " + String.format("%.20f",d) + ")");
	}


	@Override
	protected void writeObjectPropertyAssertionAxiom(OWLIndividual i1, OWLIndividual i2, OWLObjectPropertyExpression p, double d)
	{
		print("(related " + getIndividualName(i1) + " " + getIndividualName(i2) + " " + getObjectPropertyName(p) + " " + String.format("%.20f",d) + ")");
	}


	@Override
	protected void writeDataPropertyAssertionAxiom(OWLIndividual i1, OWLLiteral i2, OWLDataPropertyExpression p, double d)
	{
		OWLDatatype dat = i2.getDatatype();
		String dpName = getDataPropertyName(p);

		if (dat == null)
			print("(instance " + getIndividualName(i1) + " (= " + dpName + " " + i2.getLiteral() + ") " + String.format("%.20f",d) + " )");
		else
		{
			String datatypeName = pm.getShortForm(dat.asOWLDatatype());
			if (fuzzyDatatypes.containsKey(datatypeName))				
				print("(instance " + getIndividualName(i1) + " (some " + dpName + " " + datatypeName + ") " + String.format("%.20f",d) + " )");
			else
			{
				String l = i2.getLiteral();
				//String l2 = l.replaceAll("\\.", ",");
				//Scanner scanner = new Scanner(l2);
				//if (scanner.hasNextDouble() || scanner.hasNextInt())
				if (i2.isDouble() || i2.isInteger() || i2.isFloat())
				{
					if (! numericalDatatypes.contains(dpName))
					{
						numericalDatatypes.add(dpName);
						writeFunctionalDataPropertyAxiom(p);
						if (i2.isInteger())	
							print("(range " + getDataPropertyName(p) + " *integer* " + INTEGER_MIN_VALUE + " " + INTEGER_MAX_VALUE + " )");
						else
							print("(range " + getDataPropertyName(p) + " *real* " + String.format("%.20f",DOUBLE_MIN_VALUE) + " " + String.format("%.20f",DOUBLE_MAX_VALUE) + " )");
							
					}
					
					if (i2.isDouble())
						print("(instance " + getIndividualName(i1) + " (= " + dpName + " " + i2.parseDouble() + ") " + String.format("%.20f",d) + " )");					
					else if (i2.isInteger())
						print("(instance " + getIndividualName(i1) + " (= " + dpName + " " + i2.parseInteger() + ") " + String.format("%.20f",d) + " )");
					else 
						print("(instance " + getIndividualName(i1) + " (= " + dpName + " " + i2.parseFloat() + ") " + String.format("%.20f",d) + " )");
				}

				else
				{
					if (! stringDatatypes.contains(dpName))
					{
						stringDatatypes.add(dpName);
						writeDataPropertyDeclaration(p);
					}
					// Convert separators into "_"
					l = l.replaceAll("\\s", "_");
					
					// Replace parenthesis with "--"
					l = l.replaceAll("\\(", "--");
					l = l.replaceAll("\\)", "--");

					// Replace " with '
					l = l.replaceAll("\"", "'");

					// If first character is a number, add a "_"
					char c = l.charAt(0);
					if ((c >= '0') && (c <= '9'))
						l = "_" + l;
					print("(instance " + getIndividualName(i1) + " (= " + dpName + " \"" + l + "\" ) " + d + " )");
				}
			}
		}
	}


	@Override
	protected void writeNegativeObjectPropertyAssertionAxiom(OWLIndividual i1, OWLIndividual i2, OWLObjectPropertyExpression p, double d)
	{
		System.err.println("Negative object property assertion not supported");
		printError("NegativeObjectPropertyAssertion( " + p + " " + i1 + " " + i2 + " )");
	}


	@Override
	protected void writeNegativeDataPropertyAssertionAxiom(OWLIndividual i1, OWLLiteral i2, OWLDataPropertyExpression p, double d)
	{
		System.err.println("Negative data property assertion not supported");
		printError("NegativeDataPropertyAssertion( " + p + " " + i1 + " " + i2 + " )");
	}


	@Override
	protected void writeSameIndividualAxiom(Set<OWLIndividual> set)
	{
		System.err.println("Same individual axiom not supported");
		String setName = set.toString().replaceAll("\\[", "").replaceAll(",", "").replaceAll("\\]", "");
		printError("SameIndividual( " + setName + " )");
	}


	@Override
	protected void writeDifferentIndividualsAxiom(Set<OWLIndividual> set)
	{
		System.err.println("Different individuals axiom not supported");
		String setName = set.toString().replaceAll("\\[", "").replaceAll(",", "").replaceAll("\\]", "");
		printError("DifferentIndividuals( " + setName + " )");
	}


	@Override
	protected void writeDisjointClassesAxiom(Set<OWLClassExpression> set)
	{
		if (set.size() > 1)
		{
			String s = "(disjoint ";
			for (OWLClassExpression c : set)
				s += getShortName(c.asOWLClass()) + " ";
			s += ")";
			print(s);
		}
	}


	@Override
	protected void writeDisjointUnionAxiom(Set<OWLClassExpression> set)
	{
		if (set.size() > 1)
		{
			String s = "(disjoint-union ";
			for (OWLClassExpression c : set)
			{
				ClassExpressionType type = c.getClassExpressionType();
				if (type != ClassExpressionType.OWL_CLASS)
					exit("Concept type " + type + " not supported in disjoint union axiom");
				else
					s += getShortName(c.asOWLClass()) + " ";
			}
			s += ")";
			print(s);
		}
	}


	@Override
	protected void writeSubclassOfAxiom(OWLClassExpression subclass, OWLClassExpression superclass, double d)
	{		
//		if (superclass.isOWLThing() != false)
//		{
			ClassExpressionType type = subclass.getClassExpressionType();
			if ((type == ClassExpressionType.OWL_CLASS) && (d == 1))
				print("(define-primitive-concept " + getShortName(subclass.asOWLClass()) + " " + getClassName(superclass) + ")");
			else
				print("(implies " + getClassName(subclass) + " " + getClassName(superclass) + " " + String.format("%.20f",d) + ")");
//		}
	}


	@Override
	protected void writeEquivalentClassesAxiom(Set<OWLClassExpression> set)
	{
		String name = null;
		OWLClassExpression leftClass = null;
		for (OWLClassExpression c : set)
			if (c.getClassExpressionType() == ClassExpressionType.OWL_CLASS)
			{
				name = getShortName(c.asOWLClass());
				leftClass = c;
				break;
			}

		if (name == null)
		{
			String axiom = "(equivalent-concepts";
			for (OWLClassExpression c : set)
				axiom = axiom + " " + getClassName(c);
			axiom = axiom + " )";
			print(axiom);
		}			
		else
		{
			for (OWLClassExpression c : set)
				if (c != leftClass)
					print("(define-concept " + name + " " + getClassName(c) + " )");			
		}
	}


	@Override
	protected void writeSubObjectPropertyOfAxiom(OWLObjectPropertyExpression subProperty, OWLObjectPropertyExpression superProperty, double d)
	{
//		if (superProperty.isOWLTopObjectProperty() == false)
			print("(implies-role " + getObjectPropertyName(subProperty) + " " + getObjectPropertyName(superProperty) + " " + String.format("%.20f",d) + ")");
	}


	@Override
	protected void writeSubPropertyChainOfAxiom(List<OWLObjectPropertyExpression> chain, OWLObjectPropertyExpression superProperty, double d)
	{
		System.err.println("Subproperty chain axiom not supported");
		String setName = chain.toString().replaceAll("\\[", "").replaceAll(",", "").replaceAll("\\]", "");
		printError("SubObjectPropertyOf( ObjectPropertyChain( " + setName + " ) " + superProperty + " )");
	}


	@Override
	protected void writeSubDataPropertyOfAxiom(OWLDataPropertyExpression subProperty, OWLDataPropertyExpression superProperty, double d)
	{
//		if (superProperty.isOWLTopDataProperty() == false)
			print("(implies-role " + getDataPropertyName(subProperty) + " " + getDataPropertyName(superProperty) + " " + String.format("%.20f",d) + ")");
	}


	@Override
	protected void writeEquivalentObjectPropertiesAxiom(Set<OWLObjectPropertyExpression> set)
	{
		Iterator<OWLObjectPropertyExpression> it = set.iterator();
		OWLObjectPropertyExpression first = it.next();
		while(it.hasNext())
		{
			OWLObjectPropertyExpression property = it.next();
			print("(implies-role " + getObjectPropertyName(first) + " " + getObjectPropertyName(property) + ")");
			print("(implies-role " + getObjectPropertyName(property) + " " + getObjectPropertyName(first) + ")");
		}
	}


	@Override
	protected void writeEquivalentDataPropertiesAxiom(Set<OWLDataPropertyExpression> set)
	{
		Iterator<OWLDataPropertyExpression> it = set.iterator();
		OWLDataPropertyExpression first = it.next();
		while(it.hasNext())
		{
			OWLDataPropertyExpression property = it.next();
			print("(implies-role " + getDataPropertyName(first) + " " + getDataPropertyName(property) + ")");
			print("(implies-role " + getDataPropertyName(property) + " " + getDataPropertyName(first) + ")");
		}
	}


	@Override
	protected void writeTransitiveObjectPropertyAxiom(OWLObjectPropertyExpression p)
	{
		print("(transitive " + getObjectPropertyName(p) + ")");
	}


	@Override
	protected void writeSymmetricObjectPropertyAxiom(OWLObjectPropertyExpression p)
	{
		print("(symmetric " + getObjectPropertyName(p) + ")");
	}


	@Override
	protected void writeAsymmetricObjectPropertyAxiom(OWLObjectPropertyExpression p)
	{
		System.err.println("Asymmetric object property axiom not supported");
		printError("AsymmetricObjectProperty( " + p + " )");		
	}


	@Override
	protected void writeReflexiveObjectPropertyAxiom(OWLObjectPropertyExpression p)
	{
		print("(reflexive " + getObjectPropertyName(p) + ")");
	}


	@Override
	protected void writeIrreflexiveObjectPropertyAxiom(OWLObjectPropertyExpression p)
	{
		System.err.println("Irreflexive object property axiom not supported");
		printError("IrreflexiveObjectProperty( " + p + " )");		
	}


	@Override
	protected void writeFunctionalObjectPropertyAxiom(OWLObjectPropertyExpression p)
	{
		String name = getObjectPropertyName(p);
		if (!processedFunctionalObjectProperties.contains(name)) {
			print("(functional " + getObjectPropertyName(p) + ")");
			processedFunctionalObjectProperties.add(name);
		}
	}


	@Override
	protected void writeFunctionalDataPropertyAxiom(OWLDataPropertyExpression p)
	{
		String name = getDataPropertyName(p);
		if (!processedFunctionalDataProperties.contains(name)) {
			print("(functional " + getDataPropertyName(p) + ")");
			processedFunctionalDataProperties.add(name);
		}
	}


	@Override
	protected void writeInverseObjectPropertiesAxiom(OWLObjectPropertyExpression p1, OWLObjectPropertyExpression p2)
	{
		print("(inverse " + getObjectPropertyName(p1) + " " + getObjectPropertyName(p2) + ")");
	}


	@Override
	protected void writeInverseFunctionalObjectPropertyAxiom(OWLObjectPropertyExpression p)
	{
		print("(inverse-functional " + getObjectPropertyName(p) + ")");
	}


	@Override
	protected void writeObjectPropertyDomainAxiom(OWLObjectPropertyExpression p, OWLClassExpression c)
	{
		print("(domain " + getObjectPropertyName(p) + " " + getClassName(c) + " )");
	}


	@Override
	protected void writeObjectPropertyRangeAxiom(OWLObjectPropertyExpression p, OWLClassExpression c)
	{
		print("(range " + getObjectPropertyName(p) + " " + getClassName(c) + " )");
	}


	@Override
	protected void writeDataPropertyDomainAxiom(OWLDataPropertyExpression p, OWLClassExpression c)
	{
		print("(domain " + getDataPropertyName(p) + " " + getClassName(c) + " )");
	}


	@Override
	protected void writeDataPropertyRangeAxiom(OWLDataPropertyExpression p, OWLDataRange range)
	{
		String rangeString = null;
		String dpName = getDataPropertyName(p);
		DataRangeType type = range.getDataRangeType();

		if (type == DataRangeType.DATATYPE)
		{
			OWLDatatype datatype = range.asOWLDatatype();
			if (datatype.isString() || range.toString().equals("xsd:date") || range.toString().equals("xsd:dateTime") || range.toString().equals("xsd:anyURI") )
			{
				stringDatatypes.add(getDataPropertyName(p));
				rangeString = "*string*";
			}
			else if (datatype.isBoolean())
			{
				booleanDatatypes.add(getDataPropertyName(p));				
				rangeString = "*boolean*";
			}
		}
		else if (type == DataRangeType.DATA_INTERSECTION_OF)
		{			
			int correctness = 0;
			int isInteger = 0;
			double min = 0;
			double max = 0;

			Set<OWLDataRange> set = ((OWLDataIntersectionOf) range).getOperands();
			if (set.size() == 2)
			{
				for (OWLDataRange dr2 : set)
				{
					if (dr2.getDataRangeType() == DataRangeType.DATATYPE_RESTRICTION)
					{
						Set<OWLFacetRestriction> set2 = ((OWLDatatypeRestriction) dr2).getFacetRestrictions();
						if (set2.size() != 1)
							continue;

						OWLFacetRestriction facet = set2.iterator().next();
						String val = facet.getFacetValue().getLiteral();
						if (facet.getFacetValue().isInteger())
							isInteger++;
						double k = Double.parseDouble(val);
						if (facet.getFacet() == OWLFacet.MIN_INCLUSIVE)
						{
							min = k;
							correctness++;
						}
						else if (facet.getFacet() == OWLFacet.MIN_EXCLUSIVE)
						{
							if (isInteger != 0)
								min = k + 1;
							else
								min = k + EPSILON;
							correctness++;
						}
						else if (facet.getFacet() == OWLFacet.MAX_INCLUSIVE)
						{
							max = k;
							correctness++;
						}
						else if (facet.getFacet() == OWLFacet.MAX_EXCLUSIVE)
						{
							if (isInteger != 0)
								max = k - 1;
							else
								max = k - EPSILON;
							correctness++;
						}
					}
				}
			}

			if (correctness == 2)
			{
				if (isInteger == 2)
					rangeString = "*integer* " + ((int) min) + " " + ((int) max) ;
				else
					rangeString = "*real* " + String.format("%.20f",min) + " " + String.format("%.20f",max);
				numericalDatatypes.add(dpName);
			}
			else
			{
				System.err.println("Data property range axiom with range " + range + " not supported");
				printError("DataPropertyRange( " + p + " " + range + " )");
				return;
			}
		}
		if (rangeString != null)
		{
			writeFunctionalDataPropertyAxiom(p);
			print("(range " + dpName + " " + rangeString + " )");
		}
		else
		{
			if (type.toString().equals("DATA_ONE_OF"))
			{
				System.err.println("Data one of range axiom not supported");
				printError("DataPropertyRange( " + p + " " + range + " )");				
			}
			else
			{
				OWLDatatype rangeType = range.asOWLDatatype();
				if (rangeType.isFloat() || rangeType.isDouble() )
				{
					writeFunctionalDataPropertyAxiom(p);
					print("(range " + dpName + " *real* " + String.format("%.20f",DOUBLE_MIN_VALUE) + " " + String.format("%.20f",DOUBLE_MAX_VALUE) + " )");
					numericalDatatypes.add(dpName);
				}
				else if (isIntegerDatatype(rangeType) )
				{
					writeFunctionalDataPropertyAxiom(p);
					int[] k = getK1andK2(rangeType.toString());
					print("(range " + dpName + " *integer* " + k[0] + " " + k[1] + " )");
					numericalDatatypes.add(dpName);
				}
				else
				{
					System.err.println("Data property range axiom with range " + range + " not supported");
					printError("DataPropertyRange( " + p + " " + range + " )");		
				}
			}
		}
	}


	@Override
	protected void writeDisjointObjectPropertiesAxiom(Set<OWLObjectPropertyExpression> set)
	{
		System.err.println("Disjoint object properties axiom not supported");
		String setName = set.toString().replaceAll("\\[", "").replaceAll(",", "").replaceAll("\\]", "");
		printError("DisjointObjectProperties( " + setName + " )");
	}


	@Override
	protected void writeDisjointDataPropertiesAxiom(Set<OWLDataPropertyExpression> set)
	{
		System.err.println("Disjoint data properties axiom not supported");
		String setName = set.toString().replaceAll("\\[", "").replaceAll(",", "").replaceAll("\\]", "");
		printError("DisjointDataProperties( " + setName + " )");
	}


	/**
	 * @param args Two arguments: the input OWL 2 ontology, and the output fuzzy ontology in fuzzyDL syntax.
	 */
	public static void main(String[] args)
	{
		String[] returnValue = processParameters(args);
		FuzzyOwl2toFuzzyDL f = new FuzzyOwl2toFuzzyDL(returnValue[0], returnValue[1]);
		f.translateOwl2Ontology();
	}
	
	private boolean isReservedWord(String s)
	{
		if (s.equals("linear"))
			return true;
		if (s.equals("triangular"))
			return true;
		if (s.equals("trapezoidal"))
			return true;
		if (s.equals("crisp"))
			return true;
		if (s.equals("classical"))
			return true;
		if (s.equals("disjoint"))
			return true;
		if (s.equals("instance"))
			return true;
		if (s.equals("related"))
			return true;
		if (s.equals("domain"))
			return true;
		if (s.equals("range"))
			return true;
		
		// Avoid numbers
	    try { 
	        Double.parseDouble(s);
	        return true;
	    } catch(NumberFormatException e) { 
	        return false; 
	    }
	}


	@Override
	protected String getShortName(OWLEntity e)
	{
		String aux = pm.getShortForm(e);
		return getShortName(aux);
	}


	protected String getShortName(String aux)
	{
		aux = aux.replaceAll("\\(", "");
		aux = aux.replaceAll("\\)", "");
		if (isReservedWord(aux))
			return "_" + aux;
		else
			return aux;
	}

}
