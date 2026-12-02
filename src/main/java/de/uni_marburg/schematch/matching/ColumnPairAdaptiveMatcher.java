package de.uni_marburg.schematch.matching;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import de.uni_marburg.schematch.data.Column;
import de.uni_marburg.schematch.data.metadata.Datatype;
import de.uni_marburg.schematch.matchtask.columnpair.ColumnPair;

import de.uni_marburg.schematch.preprocessing.LabelNormalizer;
import de.uni_marburg.schematch.similarity.set.Jaccard;
import de.uni_marburg.schematch.similarity.string.Levenshtein;

public class ColumnPairAdaptiveMatcher {
	private final Jaccard<String>jaccard=new Jaccard<>();
	private final Levenshtein levenshtein=new Levenshtein();
	private final double weightLabel=0.65;
	private final double weightInstance=0.35;
	public double match(ColumnPair pair) {

        Column columnA = pair.getSourceColumn();
        Column columnB = pair.getTargetColumn();
        String labelA=String.join("",LabelNormalizer.tokens(columnA.getLabel(),LabelNormalizer.STEM));
        String labelB=String.join("",LabelNormalizer.tokens(columnB.getLabel(),LabelNormalizer.STEM));
        double labelsim=0.0;
        if(!labelA.isEmpty()&&!labelB.isEmpty()) {
        	labelsim=levenshtein.compare(labelA, labelB);
        	
        }
        Set<String>valA=getNormalizedValues(columnA);
        Set<String>valB=getNormalizedValues(columnB);
        double instanceSim=0.0;
        if(!valA.isEmpty()&&!valB.isEmpty()) {
        	instanceSim=jaccard.compare(valA, valB);
        	
        }
        double datatypeSim=1.0;
        if(!valA.isEmpty()&&!valB.isEmpty()) {
        	datatypeSim=compareDateType(columnA,columnB);
        }
        double combinedSim=weightLabel*labelsim+weightInstance*instanceSim;
        return combinedSim*datatypeSim;
        
	}
	private Set<String> getNormalizedValues(Column column){
		Set<String>val=new HashSet<>();
		for(String str:column.getValues()) {
			
			val.add(str.toLowerCase());
		}
		return val;
	}
	private double compareDateType(Column columnA,Column columnB) {
		Datatype typeA=getCleanDatatype(columnA);
		Datatype typeB=getCleanDatatype(columnB);
		
		if(typeA==typeB) {
			return 1.0;
		}
		
		if((typeA==Datatype.INTEGER&&typeB==Datatype.FLOAT)) {
			return 1.0;
		}
		if(typeA==Datatype.FLOAT&&typeB==Datatype.INTEGER) {
			return 1.0;
		}
		return 0.7;
	}
	private Datatype getCleanDatatype(Column column) {
		List<String>val=new ArrayList<>();
		for(String str:column.getValues()) {
			if(str!=null&&!str.isEmpty()) {
				val.add(str.trim());
			}
		}
		Column cleanColumn=new Column(column.getLabel(),val);
		return cleanColumn.getDatatype();
	}
	 public List<Double> matchAll(List<ColumnPair> pairs) {

	        List<Double> results = new ArrayList<>();

	        for (ColumnPair pair : pairs) {

	            double sim = match(pair);

	            results.add(sim);
	        }

	        return results;
	    }
	



}
