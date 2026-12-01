package vn.edu.hau.exam.ui.common;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;

/**
 * Base ViewModel exposing Swing-compatible observable change notifications
 * via {@link PropertyChangeSupport}. Holds zero UI component dependencies.
 */
public abstract class BaseViewModel {

    private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);

    public void addPropertyChangeListener(PropertyChangeListener listener) {
        if (listener != null) {
            pcs.addPropertyChangeListener(listener);
        }
    }

    public void removePropertyChangeListener(PropertyChangeListener listener) {
        if (listener != null) {
            pcs.removePropertyChangeListener(listener);
        }
    }

    protected void firePropertyChange(String propertyName, Object oldValue, Object newValue) {
        pcs.firePropertyChange(propertyName, oldValue, newValue);
    }

    protected void firePropertyChange(String propertyName, boolean oldValue, boolean newValue) {
        pcs.firePropertyChange(propertyName, oldValue, newValue);
    }

    protected void firePropertyChange(String propertyName, int oldValue, int newValue) {
        pcs.firePropertyChange(propertyName, oldValue, newValue);
    }

    /**
     * Releases any service listeners or resources held by this ViewModel.
     */
    public void dispose() {
    }
}
