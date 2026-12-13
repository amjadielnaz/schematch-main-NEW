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
import de.uni_marburg.schematch.matching.similarity.instance.DistributionShapeMatcher;
import de.uni_marburg.schematch.similarity.string.Levenshtein;

public class ColumnPairAdaptiveMatcher {
	//private final Jaccard<String>jaccard=new Jaccard<>();
	private final DistributionShapeMatcher distribution=new DistributionShapeMatcher();
	private final Levenshtein levenshtein=new Levenshtein();
	private final double weightLabel=0.80;
	private final double weightInstance=0.20;
    public ColumnPairAdaptiveMatcher() {
    }
	  public double match(ColumnPair pair) {
	        return match(pair, 0);
	        }

	public double match(ColumnPair pair,int mode) {

        Column columnA = pair.getSourceColumn();
        Column columnB = pair.getTargetColumn();
        String labelA=String.join("",LabelNormalizer.tokens(columnA.getLabel(),LabelNormalizer.STEM));
        String labelB=String.join("",LabelNormalizer.tokens(columnB.getLabel(),LabelNormalizer.STEM));
        double labelsim=0.0;
        if(!labelA.isEmpty()&&!labelB.isEmpty()) {
        	labelsim=levenshtein.compare(labelA, labelB);
        	
        }
        
        //Set<String>valA=getNormalizedValues(columnA);
        //Set<String>valB=getNormalizedValues(columnB);
        double instanceSim = distribution.match(columnA, columnB);
        //if(!valA.isEmpty()&&!valB.isEmpty()) {
        	//instanceSim=jaccard.compare(valA, valB);
        	
        //}
        double datatypeSim = compareDateType(columnA, columnB);
        double combinedSim=weightLabel*labelsim+weightInstance*instanceSim;
        if(mode==0) {
        	//alle
        	return combinedSim *datatypeSim;
        }else if(mode==1){
        	//ohne Label
        	return instanceSim *datatypeSim;
        	
        }else if(mode==2) {
        	//ohne Instance
        	return labelsim*datatypeSim;
        }else if(mode==3) {
        	//ohne DateTyep
        	return combinedSim;
        }
        throw new IllegalArgumentException("Invalid mode!");
        
        
        
        
        
	}
	/*private Set<String> getNormalizedValues(Column column){
		Set<String>val=new HashSet<>();
		for(String str:column.getValues()) {
			if(str==null||str.isBlank()) {
				continue;
			}
			
			String[] tokens=str.toLowerCase().trim().split("\\s+");
			for(String token:tokens) {
				val.add(token);
				
			}
			
		}
		return val;
		
	}*/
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

	            double sim1 = match(pair,0);
	            double sim2=match(pair,1);
	            double sim3=match(pair,2);
	            double sim4=match(pair,3);
	            
	            results.add(sim1);
	            results.add(sim2);
	            results.add(sim3);
	            results.add(sim4);
	        }

	        return results;
	    }
	



}
